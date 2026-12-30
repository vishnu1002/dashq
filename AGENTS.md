# AGENTS.md

`dashq` is a local-only Android dashboard for the TVS iQube cluster. One Gradle module, `:phone` (`dev.dashq.phone`), mixing Java (BLE/service/notifications) and Kotlin (Compose UI, pure logic). The app deliberately has no `INTERNET` permission; don't add network access or server-backed features.

## Build, test, install

From the repo root in PowerShell:

```powershell
. ..\..\env.ps1                 # Morphe root env: JDK 21 + Android SDK; skip only if your shell already has them
.\gradlew.bat :phone:testDebugUnitTest
.\gradlew.bat :phone:assembleDebug
adb install -r phone\build\outputs\apk\debug\phone-debug.apk
```

- Single test class: `.\gradlew.bat :phone:testDebugUnitTest --tests "dev.dashq.phone.IqubeFrameTest"` (append `.methodName` for one test).
- `phone/build.gradle.kts` uses `compileSdk = 37`; AGP 9.1 warns it was tested only through 36.1, yet the build succeeds.
- Checks: Spotless (ktlint + google-java-format, ratcheted to `origin/main`), Android Lint with `phone/lint-baseline.xml`, and JVM unit tests.
- Verify locally: `.\gradlew.bat spotlessCheck :phone:lintDebug :phone:testDebugUnitTest`; auto-format with `.\gradlew.bat spotlessApply`.
- CI runs the same checks in `.github/workflows/checks.yml`.
- Tests: JVM unit tests and Robolectric Compose UI tests under `src/test/java` / `src/test/kotlin`; no instrumented tests yet (see `docs/testing.md`).
- Release builds use R8 + resource shrinking (`phone-release.apk`, ~1.4 MB). Signing reads `DASHQ_RELEASE_*` Gradle properties from `~/.gradle/gradle.properties`; without them the APK is unsigned (`phone-release-unsigned.apk`). Smoke-test a signed release after dependency changes.
- Once a change is verified (tests, and the emulator for UI), always install the debug APK on the user's phone before handing it back.

## Architecture

- Single module; layers are packages. `core/` is pure Kotlin and must not import `android.*`. `data/` is ride persistence. `ui/` is Compose. Source sets are split: Java in `src/main/java`, Kotlin in `src/main/kotlin` (mirror this in tests).
- `BleController` (Java singleton, use `BleController.get(context)`) owns the GATT link, reconnect logic, heartbeat, serialized write queue, and ride recording. `DashService` is the foreground service that owns its lifecycle; `MainActivity` and `DashTileService` drive it with CONNECT/DISCONNECT intents.
- `DashCompose` is a global Compose state bridge mutated by Java callbacks. BLE callbacks post to the main thread before touching it; preserve that pattern.
- `DashNotificationListener` turns Google Maps/call notifications into cluster packets via `BleLink`, the static writer bridge.
- No standalone Kotlin plugin: AGP 9 provides Kotlin; only the Compose plugin is applied at the root.

## Protocol and runtime gotchas

- Cluster frames are 20 bytes. Format and offsets are in `capture/README.md` and the `IqubeFrame` KDoc. Checksum failure is informational only - real frames often fail it, so don't reject frames for it.
- The cluster streams telemetry only while the phone sends the `5B 4A` status heartbeat every 5 s.
- All GATT writes must go through `BleController`'s queue (`writeToScooter` -> `drainWriteQueue`); only one write may be in flight.
- Log tag is `DashqBle`; persisted logs go to `Android/data/dev.dashq.phone/files/logs/dashq-*.log`. Decode captures with `capture/decode-frames.ps1`.
- Settings live in SharedPreferences `dashq`; ride history is `files/rides.tsv` (CSV import/export through SAF).
- Notification forwarding needs the user to grant notification access manually; nav/call behavior cannot be fully tested without it.

## Docs

- `docs/STATUS.md` = feature status/research; `docs/MIGRATION_PLAN.md` = Java-to-Compose plan; `docs/REDESIGN_PLAN.md` = full-screen TFT UI redesign spec and task tracker; `docs/CODE_REVIEW.md` = known bugs/improvements.
- `docs/reference-links.md` = Android/Compose reference URLs; `docs/android-skills.md` = installed Android agent skills (from android/skills, Apache 2.0).
- `docs/testing.md` = test strategy and commands (unit, Compose/Robolectric UI, coverage, deferred screenshots).
- `docs/emulator.md` = headless emulator setup (AVD `dashq`, serial `emulator-5554`) for UI screenshots and instrumented tests.
- `docs/performance.md` = Compose performance audit findings and follow-ups.
- Project skills live in `.opencode/skills/` (`dashq-ble`, `dashq-verify`, plus the installed Android ones); load them with the `skill` tool when relevant.
- Trust source and Gradle files over docs when they disagree.

## Working style

- Use the **ponytail** OpenCode plugin/skill for upcoming development (`/ponytail full` by default; see `ponytail`/`ponytail-help`). Prefer the smallest change that fully solves the task, avoid over-engineering, and follow the ponytail reply/check rules.

## Keeping docs current

Whenever a feature or bug fix is completed, update the matching document in the same change - never leave it for later:

- Feature or behavior change -> `docs/STATUS.md` (move the item out of planned, update the tables).
- Migration task -> `docs/MIGRATION_PLAN.md` (tick the task and the progress table).
- Bug or improvement -> `docs/CODE_REVIEW.md` (change its status to Fixed/Closed).
- Build, architecture or workflow change -> `README.md` and this file.

Commit the doc update together with the code, and check `git status` before handing work back: every completed item must be reflected in a tracked doc.
