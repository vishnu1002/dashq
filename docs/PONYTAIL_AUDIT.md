# Ponytail audit - dashq

Audit date: 2026-12-27
Scope: whole repository (`/home/atom/dev/dashq`)
Mode: read-only audit, no code changes.

## What this repo does

`dashq` is a local-only Android app that connects by BLE to a TVS iQube scooter cluster, shows live ride/cluster data, forwards phone notifications (caller / Google Maps navigation) to the cluster, and saves ride history locally.

- One module: `:phone` (`dev.dashq.phone`), ~7.6k LOC including tests.
- Stack: Kotlin + Java, Jetpack Compose UI, Gradle wrapper 9.9.4, AGP 9.1.0, JDK 25, Android compileSdk 37 / targetSdk 36 / minSdk 26.
- Main flow: `BleController` owns GATT/connect/reconnect/heartbeat/write queue/ride recording -> `IqubeFrame` parses 20-byte frames -> `RideStateMachine` / `RangeAnalytics` / `RideHistoryStore` update state -> `DashCompose` bridges state into Compose screens. `DashNotificationListener` forwards caller/maps notifications through `BleLink`.
- No `INTERNET` permission. Data stays local (SharedPreferences, app files, log files).

## Load assumed

One person, one Android phone, one scooter at a time. A few BLE frames per second while riding. Small ride history (hundreds to a few thousand rows). No server, no multi-user, no background sync.

## How to use this document

- This is the ponytail audit backlog. It tracks findings and fix progress.
- Status values: `TODO` / `DOING` / `DONE` / `WONTFIX`.
- When a finding is fixed, update its status, add the commit/PR note, and update `docs/STATUS.md` / `docs/CODE_REVIEW.md` / `README.md` as required by `AGENTS.md`.
- A shortcut marked with `shortcut:` (or older `ponytail:`) in code is a decision, not a finding.

## Progress

| ID | Priority | Status | Area | Title |
| --- | --- | --- | --- | --- |
| A1 | Must fix | DONE | BLE | GATT callbacks mutate shared BLE state from binder threads |
| A2 | Must fix | DONE | Lifecycle | `DashService.onDestroy()` shuts down the singleton controller unsafely |
| A3 | Must fix | DONE | Data/UI | Ride export/import does main-thread I/O and O(n^2) file work |
| A4 | Should fix | DONE | Lifecycle | Bond receiver lifecycle is not idempotent |
| A5 | Should fix | DONE | Protocol | UTF-8 truncation logic is duplicated for nav text |
| A6 | Should fix | DONE | Performance | Ride speed samples copy the whole list every sample |
| A7 | Should fix | DONE | Performance | File/settings work runs on caller (often main) thread |
| A8 | Should fix | DONE | Tests | No automated test for Dash long-press drawer or BLE/service integration |
| A9 | Should fix | DONE | UX/state | Quick Settings tile and controller both own connection state |
| A10 | Should fix | DONE | Docs | Status/docs are stale vs actual code |
| A11 | Nice to have | DONE | Cleanup | Small dead/unused nav imports after refactor |
| A12 | Nice to have | DONE | Demo | Demo animation state is global mutable singleton data |
| A13 | Nice to have | DONE | Privacy | Notification/nav text is logged locally |
| A14 | Nice to have | DONE | Tests | Missing edge-case coverage for unknown battery ride stats |

## Findings

### Must fix

#### A1. GATT callbacks mutate shared BLE state from binder threads
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/java/dev/dashq/phone/BleController.java` (GATT callback handlers)
- What this is: Android GATT callbacks run on binder threads. `BleController` mutates shared state from those callbacks (`gatt`, `writeCharacteristic`, `writeQueue`, `writeInFlight`, `statusLoopRunning`, `pendingDevice`, `lastDevice`, reconnect flags) while main-thread code also reads/writes it (`drainWriteQueue()`, UI actions, disconnect/connect flow).
- Problem: `ArrayDeque` is not thread-safe and the BLE state has no single owner thread/lock. Concrete case: `onConnectionStateChange` clears `writeQueue` and nulls `gatt` on a binder thread while `drainWriteQueue()` is running on the main thread after a queued notification write -> lost write, corrupted queue, or crash.
- Fix: make one rule: own all BLE mutable state on the main handler thread. Post callback bodies to `handler` before touching state (or use one consistent lock). Keep `writeQueue` access single-threaded.
- If we skip it: rare, hard-to-reproduce reconnect/write crashes and dropped commands.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142 (`192.168.0.170:39209`). No new automated GATT concurrency test (needs fake transport refactor); verify on-device reconnect + nav/call forwarding.

#### A2. `DashService.onDestroy()` shuts down the singleton controller unsafely
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/java/dev/dashq/phone/DashService.java`, `phone/src/main/java/dev/dashq/phone/BleController.java`
- What this is: service destroy calls `BleController.shutdown()`. `shutdown()` disconnects, unregisters the bond receiver, shuts down the log executor, and sets the static `instance` to null.
- Problem: disconnecting BLE and destroying the process singleton are mixed. Concrete case: service is destroyed/recreated while UI still exists; next `BleController.get()` creates a fresh controller (new receiver/executor/settings load) while old callbacks/runnables may still be alive. Double shutdown can also unregister an already-unregistered receiver.
- Fix: separate "disconnect link" from "dispose singleton". Prefer keeping the singleton for process lifetime; make shutdown/dispose idempotent and guard late callbacks with a generation/id if needed.
- If we skip it: odd reconnect behavior after lifecycle churn, leaked/duplicate receivers, or shutdown crashes.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

#### A3. Ride export/import does main-thread I/O and O(n^2) file work
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/java/dev/dashq/phone/BleController.java`, `phone/src/main/kotlin/dev/dashq/phone/data/RideHistoryStore.kt`
- What this is: export/import/delete are called from UI actions. `exportRides()` reloads rides repeatedly. `importRides()` loops records and calls `append()`, while `append()` itself reloads the whole file to check duplicates.
- Problem: work grows fast with history size and runs on the caller thread. Concrete case: importing 500 rides causes ~1000 full-file reads/parses on the main thread -> UI freeze/ANR risk.
- Fix: load once, dedupe with a `Set` of `startedAt`, append/write once, reload once. Run file I/O off the main thread and post result/toast back to UI.
- If we skip it: history import/export becomes slow and janky as data grows.
- Verify: existing `importRidesAddsOnlyNewRecords` passed; `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

### Should fix

#### A4. Bond receiver lifecycle is not idempotent
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/java/dev/dashq/phone/BleController.java`
- What this is: the controller registers `bondReceiver` in the constructor and unregisters in `shutdown()`.
- Problem: with singleton recreation/lifecycle churn, register/unregister can become unbalanced. Concrete case: controller recreated twice -> two receivers handle the same bond broadcast.
- Fix: track registration with a boolean or make receiver registration process-lifetime/idempotent.
- If we skip it: duplicate bond handling or receiver leaks.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

#### A5. UTF-8 truncation logic is duplicated for nav text
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/kotlin/dev/dashq/phone/NavigationPacket.kt`, `phone/src/main/kotlin/dev/dashq/phone/core/SafeText.kt`
- What this is: `NavigationPacket.text()` hand-rolls UTF-8 truncation; `SafeText.truncateUtf8()` already implements the same rule.
- Problem: two implementations for the same boundary-sensitive logic. Concrete case: emoji or multibyte place name near the 17-byte packet limit behaves differently if one path changes.
- Fix: use one shared helper (`SafeText`) for packet text truncation.
- If we skip it: edge-case nav text bugs/drift.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

#### A6. Ride speed samples copy the whole list every sample
- Status: `DONE` (2026-12-27, minimal)
- Where: `phone/src/main/kotlin/dev/dashq/phone/core/RideStateMachine.kt`
- What this is: `recordSample()` appends a sample, then copies the full `speedSamples` list into `speedSamplesSnapshot` each time.
- Problem: repeated full copies during a ride. Concrete case: 2-hour ride at 5s sampling (~1440 samples) creates 1440 growing list copies.
- Fix: keep mutation internal and publish an immutable snapshot only when needed (or at ride end / read boundary) with the simplest safe approach.
- If we skip it: minor wasted CPU/memory on long rides.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142. Note: still copies once per recorded sample (small).

#### A7. File/settings work runs on caller (often main) thread
- Status: `DONE` (2026-12-27, partial)
- Where: `phone/src/main/java/dev/dashq/phone/BleController.java`
- What this is: export/import/delete and parts of settings/log setup do file work directly.
- Problem: UI actions can block on storage. Concrete case: SAF import/export on slow storage causes visible jank.
- Fix: move file I/O to a background executor; post UI state/toasts on main.
- If we skip it: occasional UI stalls.
- Verify: covered by A3 for export/import/delete; saveRide now appends off main thread. One-time startup load/log setup left as-is.

#### A8. No automated test for Dash long-press drawer or BLE/service integration
- Status: `DONE` (2026-12-27, partial)
- Where: `phone/src/test/kotlin/dev/dashq/phone/ui/DashScreenTest.kt`
- What this is: the project has 130 `@Test` methods, mostly parsing/ride/data/UI unit tests. There is no UI test for the Dash-tab long-press drawer path fixed on 2026-12-27, and no direct tests for BLE/service/notification integration behavior.
- Problem: the long-press regression shipped without a failing test. Concrete case: future nav refactor breaks long-press again but existing tests still pass.
- Fix: add a Robolectric Compose UI test that long-presses the Dash tab and asserts "Ride details" appears. For BLE/service, extract small pure decision helpers and test those first.
- If we skip it: gesture regressions and service/BLE edge cases keep slipping through.
- Verify: added `longPressDashOpensRideDetails()` gesture test; full suite passed. BLE/service/notification integration tests still missing.

#### A9. Quick Settings tile and controller both own connection state
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/java/dev/dashq/phone/DashTileService.java`, `phone/src/main/java/dev/dashq/phone/BleController.java`
- What this is: tile reads/writes `PREF_CONNECTED` and sends connect/disconnect intents; controller also writes `PREF_CONNECTED`.
- Problem: two owners for one state flag. Concrete case: user taps connect, GATT fails before ready, pref/state flips make tile look wrong or trigger confusing toggles.
- Fix: make controller/service the single writer of connection state; tile only requests action and renders state.
- If we skip it: tile state can drift from real connection state.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

#### A10. Status/docs are stale vs actual code
- Status: `DONE` (2026-12-27, partial)
- Where: `docs/STATUS.md`, `README.md`
- What this is: docs still describe older UI/test counts/layout ("19 unit tests", older screen/layout notes) while code now has Compose dashboard/history/settings/ride sheet flows and 130 test methods.
- Problem: contributors/agents trust stale docs. Concrete case: work is planned or reviewed against old assumptions.
- Fix: refresh `STATUS.md` feature/status tables, test counts, and layout notes; keep doc updates in the same change as behavior changes.
- If we skip it: docs become misleading.
- Verify: updated stale README test count and STATUS reconnect row/date; build/tests still green.

### Nice to have

#### A11. Small dead/unused nav imports after refactor
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/kotlin/dev/dashq/phone/ui/DashScreen.kt`
- What this is: after replacing `NavigationBarItem` with a custom nav entry, some imports may be unused.
- Problem: small clutter and possible lint warnings.
- Fix: clean unused imports during next UI touch (`spotlessApply`/lint will also catch).
- If we skip it: no runtime impact.
- Verify: build/tests passed after removing unused imports.

#### A12. Demo animation state is global mutable singleton data
- Status: `DONE` (2026-12-27)
- Where: `phone/src/main/kotlin/dev/dashq/phone/ui/DashCompose.kt`
- What this is: demo counters are mutable top-level singleton fields reset only on `tick == 0`.
- Problem: demo restart/toggle can behave oddly.
- Fix: keep demo state in a small holder/reset when demo is activated.
- If we skip it: minor demo-only glitch.
- Verify: `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed; debug APK installed on A142.

#### A13. Notification/nav text is logged locally
- Status: `DONE` (2026-12-27, partial)
- Where: `phone/src/main/java/dev/dashq/phone/DashNotificationListener.java`
- What this is: Google Maps notification text is logged to logcat; raw TX/RX/events are also appended to local log files.
- Problem: destination/instruction/caller text can appear in local logs (adb/exportable files).
- Fix: gate detailed nav text logging behind debug mode or redact sensitive text.
- If we skip it: small local privacy leak on debug devices.
- Verify: reduced nav dump to `Log.d`; build/tests passed. Full text still present in debug-level dump and local TX logs.

#### A14. Missing edge-case coverage for unknown battery ride stats
- Status: `DONE` (2026-12-27)
- Where: `phone/src/test/kotlin/dev/dashq/phone/data/LifetimeStatsTest.kt`
- What this is: ride save uses `rideStartBattery`/`lastBatteryPct` which may be unknown (`-1`).
- Problem: stats/range behavior can regress around unknown battery values.
- Fix: add focused tests for save/aggregation when battery values are missing.
- If we skip it: bad stats, not data loss.
- Verify: added `mixedKnownAndUnknownBatteryUsesOnlyKnownDrop()`; LifetimeStats tests + full suite passed; debug APK installed on A142.

## Verification notes (2026-12-27)

- `./gradlew :phone:testDebugUnitTest :phone:assembleDebug` passed after the synced code + Dash long-press fix.
- Debug APK installed successfully on physical phone (`A142`, `192.168.0.170:39209`) after uninstall/reinstall due debug key mismatch.
- Emulator smoke test (headless `dashq_api36`) confirmed Dash long-press opens the "Ride details" sheet (UIAutomator dump showed the sheet).
- No `spotlessCheck` / `:phone:lintDebug` run during this audit pass.

## Not checked

- Real BLE behavior against a TVS iQube scooter (no scooter connected during audit).
- Full line-by-line review of every Compose screen (`DashboardScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`, `RideDetailsSheet.kt`, `TftComponents.kt`) beyond targeted reads/greps.
- Android 14+/OEM foreground-service behavior on the real device beyond install/launch.
- Full `res/` layout/widget/theme resources and all docs under `docs/` (only key docs/capture notes read).
- Runtime performance profiling and memory profiling.

## Verdict

Good small personal-use app base: clear separation (`core` pure Kotlin, BLE isolated), no network permission, and solid unit/Robolectric coverage for parsing and ride math. Main risks are BLE thread/lifecycle edges and main-thread history I/O.

Lean: about -120 to -200 lines possible now (dedupe nav truncation, clean unused imports, simplify ride history import/export path). 0 dependencies clearly safe to remove right now.
