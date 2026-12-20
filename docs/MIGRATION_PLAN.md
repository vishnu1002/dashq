# dashq - migration plan: Java Views -> Kotlin + Compose M3 Expressive

Created: 2026-12-19
Status: in progress

Current state (2026-12-20): Kotlin + Compose M3 Expressive UI is live, the core
(`IqubeFrame`, `NavText`, `NavigationPacket`) is Kotlin, `RideStateMachine` and
`RideHistoryStore` exist with tests, and BLE now runs in a foreground service
(`DashService`) driven by the app and the Quick Settings tile. Remaining work is
mostly the ride-recording features and the final core/service migration.

Goal: move the dashq UI to Kotlin + Jetpack Compose with Material 3 Expressive,
keep the BLE/protocol logic correct during the move, and end with a clean,
tested Kotlin codebase. No Rust.

---

## 1. Decisions

| Decision | Choice | Reason |
| --- | --- | --- |
| UI stack | Compose + Material 3 Expressive | Requested look; Expressive APIs are Compose-only |
| Migration path | Kotlin UI + Java core first | Lowest risk; BLE/parser code is working and tested |
| Rust | Rejected | BLE needs Android APIs anyway; no CPU-bound work; adds NDK/JNI/size/debug cost |
| Module layout | Single Gradle module, layered packages | Small app; extract `:core` only if build times demand it |
| Test strategy | Pure logic on JVM, BLE behind an interface, Compose UI tests, device E2E | Every layer testable without a scooter |

---

## 2. Target structure

```
phone/src/main/java/dev/dashq/phone/      # existing Java (temporary)
phone/src/main/kotlin/dev/dashq/phone/    # new Kotlin
├── core/        pure logic, no Android imports
│   ├── IqubeFrame.kt
│   ├── NavText.kt
│   ├── NavigationPacket.kt
│   └── RideStateMachine.kt
├── ble/         Android BLE
│   ├── BleTransport.kt        interface (fakeable)
│   ├── GattClient.kt
│   ├── StatusPacket.kt
│   └── RiderNamePacket.kt
├── service/     foreground service owning the link
│   └── DashService.kt
├── data/        rides + settings storage
│   ├── RideStore.kt
│   └── SettingsStore.kt
└── ui/          Compose
    ├── theme/   Color, Type, Shape, Motion
    ├── components/
    └── screens/ Dashboard, Log, Settings, History
```

Rule: `core/` must never import `android.*`. That keeps it fast to test and easy to
reuse (or later port to another platform).

---

## 3. Phases and tasks

Status values: `Not started` / `In progress` / `Done` / `Blocked`.

### Phase 0 - Bootstrap (build + theme)

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P0-1 | Enable Kotlin via AGP 9 built-in Kotlin (no standalone Kotlin plugin) | - | Done |
| P0-2 | Add Compose BOM, Material3 (Expressive), activity-compose, lifecycle-runtime-compose | P0-1 | Done |
| P0-3 | Set `android.useAndroidX=true`, enable `buildFeatures.compose` | P0-1 | Done |
| P0-4 | Create `ui/theme` with M3 Expressive color roles, type scale, shapes, motion scheme | P0-2 | Done |
| P0-5 | Enable dynamic color on Android 12+ with fallback palette | P0-4 | Done |
| P0-6 | Compose dashboard shell (speed hero, stat cards, controls, raw log) | P0-4 | Done |
| P0-7 | Build, install and verify on the A142 | P0-6 | Done |

Exit criteria: the app launches a Compose screen with the Expressive theme; the
existing Java BLE code is still present and untouched.

### Phase 1 - State bridge

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P1-1 | Define immutable `DashState` (link, speed, battery, range, odo, trip, mode, ignition, last frame time) | P0-6 | Not started |
| P1-2 | `DashStateHolder` exposing `StateFlow<DashState>` | P1-1 | Not started |
| P1-3 | Java BLE callbacks publish into the holder | P1-2 | Not started |
| P1-4 | Dashboard collects state and renders live values | P1-2 | Not started |
| P1-5 | Unit test the state reducer with synthetic frames | P1-2 | Not started |

Exit criteria: live speed/battery/range shown by the Compose UI.

### Phase 2 - Foreground service

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P2-1 | Create `DashService` (foreground, type connectedDevice) that owns the BLE link | P1-3 | Not started |
| P2-2 | Notification channel + POST_NOTIFICATIONS handling | P2-1 | Not started |
| P2-3 | UI binds/observes service state instead of owning GATT | P2-1 | Not started |
| P2-4 | Auto-connect and re-subscribe across ignition cycles | P2-1 | Not started |
| P2-5 | Verify the three power flows (phone/scooter on-off combinations) | P2-4 | Not started |
| P2-6 | Verify recording/logging with the screen off | P2-4 | Not started |

Exit criteria: data and logging survive backgrounding and ignition cycles.

### Phase 3 - Core migration to Kotlin

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P3-1 | Port `IqubeFrame` to Kotlin, port its tests first | P0-1 | Done |
| P3-2 | Port `NavText` and `NavigationPacket` with tests | P3-1 | Done |
| P3-3 | Add `RideStateMachine` (start/pause/resume/end) with JVM tests | P3-1 | Done |
| P3-4 | Define `BleTransport` interface and a fake implementation | P3-1 | Not started |
| P3-5 | Port `GattClient` to Kotlin behind `BleTransport`, test with the fake | P3-4 | Not started |
| P3-6 | Remove the replaced Java classes | P3-2, P3-5 | Not started |

Exit criteria: no Java duplicates, all tests green, identical behavior.

### Phase 4 - UI migration

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P4-1 | Dashboard screen (speed hero, battery/range, trip/mode, link chip) | P1-4 | Done |
| P4-2 | Raw log screen (monospace, clear/mark) | P4-1 | Not started |
| P4-3 | Settings screen (rider name, overspeed threshold, service interval) | P4-1 | Not started |
| P4-4 | History screen (after the ride recorder exists) | P4-1 | Not started |
| P4-5 | Compose UI tests for key states (connected, waiting, no data, values) | P4-1 | Not started |
| P4-6 | Feature parity checklist against the current app | P4-1..P4-4 | Not started |

Exit criteria: every current dashq feature exists in Compose with tests.

### Phase 5 - Features

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P5-1 | E1 cluster identity card | P4-6 | Not started |
| P5-2 | E2 overspeed alert | P4-6 | Not started |
| P5-3 | E3 service reminder | P4-6 | Not started |
| P5-4 | E4 Trip A/B display + reset detection | P4-6 | Not started |
| P5-5 | E5-E9 metrics/snapshot | P3-3, P4-6 | Not started |
| P5-6 | M2 ride recorder + M3 segmentation | P5-5 | Not started |
| P5-7 | E10 export + M4 lifetime stats | P5-6 | Not started |
| P5-8 | M5 widget / QS tile | P4-6 | Not started |
| P5-9 | M6 geofence, M7 crash detection | P4-6 | Not started |
| P5-10 | E11 parking text, E12 custom text | P4-6 | Not started |
| P5-11 | M8 climate text, M9 trip reset | P4-6 | Not started |

See `STATUS.md` section 3 for the full feature descriptions.

### Phase 6 - Polish and release

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| P6-1 | Dark/light and dynamic-color check on device | P4-1 | Not started |
| P6-2 | Performance pass: cold start, recomposition, frame time | P4-6 | Not started |
| P6-3 | APK size budget check | P4-6 | Not started |
| P6-4 | Accessibility: contrast, font scale, TalkBack | P4-6 | Not started |
| P6-5 | Release signing + versioned build | P6-1..P6-4 | Not started |

---

## 4. Testing matrix

| Layer | What | Tools | Where |
| --- | --- | --- | --- |
| Pure logic | Frame parser, packet builders, nav text | JUnit on JVM | local (`testDebugUnitTest`) |
| Ride state machine | Synthetic frame sequences | JUnit on JVM | local |
| BLE client | Connect/subscribe/retry with `FakeBleTransport` | JUnit on JVM | local |
| Service | Start/stop/background/reconnect | Instrumented + manual | phone |
| Compose UI | Each screen state | `createComposeRule` | phone/emulator |
| Protocol regression | Golden frames from real captures | JUnit + `capture/` fixtures | local |
| End-to-end | Real scooter flows | Manual checklist | phone + iQube |

Golden rule: a class that touches `android.*` is not unit-tested directly - it sits
behind an interface so the logic can be tested with a fake.

---

## 5. Size and performance budgets

| Metric | Budget |
| --- | --- |
| Debug APK | < 12 MB |
| Release APK (R8) | < 8 MB |
| Cold start | < 1.5 s |
| UI frame time | no sustained jank while frames arrive (~5/s) |
| Background battery | no wake locks beyond the active BLE connection |

Mitigations: no image-loading library, no DI framework, minimal Compose dependencies,
immutable state, `derivedStateOf` where useful, R8 with the Compose defaults.

---

## 6. Risks and mitigations

| Risk | Mitigation |
| --- | --- |
| Compose bloats the APK | Keep dependencies minimal; measure at P6-3 |
| Regressions while porting core | Port tests first, one class at a time |
| BLE threading bugs | All GATT events post into one state holder |
| Java/Kotlin interop friction | Keep interfaces small (`BleTransport`, `DashState`) |
| Scooter behavior unknown for some fields | Capture and document; never guess silently |
| Device differences across iQube variants | Identity card + variant flags from `0x6D`/`0x9D` |
| App killed in background | Foreground service in Phase 2 |

---

## 7. Progress

Tasks: 11 done of 46 total.

| Phase | Tasks | Done | Status |
| --- | --- | --- | --- |
| P0 Bootstrap | 7 | 7 | Done |
| P1 State bridge | 5 | 0 | Not started |
| P2 Foreground service | 6 | 0 | Not started |
| P3 Core to Kotlin | 6 | 3 | In progress |
| P4 UI migration | 6 | 1 | In progress |
| P5 Features | 11 | 0 | Not started |
| P6 Polish/release | 5 | 0 | Not started |

---

## 8. Decision log

| Date | Decision |
| --- | --- |
| 2026-12-19 | UI moves to Compose Material3 Expressive (Kotlin). |
| 2026-12-19 | Keep BLE/parser in Java first; migrate the core to Kotlin gradually with tests. |
| 2026-12-19 | Rust rejected: no CPU-bound core, BLE needs the Android framework, adds size and complexity. |
| 2026-12-19 | Single module with layered packages; extract a pure `:core` only if needed. |
| 2026-12-19 | AGP 9 provides built-in Kotlin, so no standalone `org.jetbrains.kotlin.android` plugin is applied. |
| 2026-12-19 | Profile picture transfer is not pursued (iQube disables it); wallpaper/docs stay conditional. |

---

## 9. Definition of done

- Compose UI with Material3 Expressive theme and dynamic color.
- All current features present, with the same BLE behavior on the real scooter.
- No Java UI code left; core is Kotlin with tests (or explicitly documented exceptions).
- Unit tests + Compose UI tests green; device E2E checklist passed.
- Release APK within the size budget, signed.
- `STATUS.md` and this plan updated.
