# Testing

Last updated: 2026-12-20

## Current state

- JUnit 4 JVM unit tests only: frame decoding, navigation packets/text, ride state
  machine, range analytics, ride history store, lifetime stats, demo rides, safe text.
- No Robolectric, Compose UI tests, screenshot tests, instrumented tests or coverage yet.
- The app is hybrid: Compose screens, Java BLE/service code, RemoteViews widget.

## Strategy

| Layer | Tool | Where | What |
| --- | --- | --- | --- |
| Pure logic | JUnit 4 | `src/test` (JVM) | `core/`, `data/` - no Android imports |
| UI behavior | Compose UI Test + Robolectric | `src/test` (JVM) | Screens render the right state and react to taps |
| Device checks | adb + manual | phone | BLE link, cluster writes, widget, tile |
| E2E (small) | Compose/UI Automator on device | `src/androidTest` (later) | Demo journey, connect with a fake transport |
| Screenshot tests | Compose screenshot tool (deferred) | - | See below |

Rules:

- Prefer semantic matchers (`onNodeWithText`, `onNodeWithContentDescription`). Use
  `testTag` only when more than three matchers would be needed.
- Test state restoration for state kept with `rememberSaveable`.
- Use `DeviceConfigurationOverride` for window sizes and font scale (1.5) once the
  adaptive layout work starts.
- Do not unit test Activities or Compose layouts for business logic - test the state
  reducers instead.

## Commands

```powershell
. ..\..\env.ps1

.\gradlew.bat :phone:testDebugUnitTest
.\gradlew.bat :phone:testDebugUnitTest --tests "dev.dashq.phone.IqubeFrameTest"
.\gradlew.bat :phone:testDebugUnitTest --tests "dev.dashq.phone.ui.DashScreenTest"

# Coverage (HTML + XML)
.\gradlew.bat :phone:jacocoTestReport
# report: phone\build\reports\jacoco\jacocoTestReport\html\index.html
```

## Dependencies

- `junit:junit:4.13.2`
- `org.robolectric:robolectric:4.18.1` - runs Compose UI tests on the JVM
- `androidx.test:core:1.7.0`
- Compose BOM + `androidx.compose.ui:ui-test-junit4`
- `androidx.compose.ui:ui-test-manifest` (debug) - provides the test `ComponentActivity`
- JaCoCo 0.8.16 for coverage

`testOptions.unitTests.isIncludeAndroidResources = true` is required by Robolectric.

## Deferred

- **Screenshot tests**: AGP 9.1 is below 9.5.0-alpha03, so the test-suite setup is not
  available; the legacy `com.android.compose.screenshot` plugin is deprecated. Revisit
  when AGP is upgraded.
- **Instrumented tests** (`androidTest`): device-only flows (permissions dialogs,
  notifications, real BLE). A headless emulator is set up for this - see
  [`emulator.md`](emulator.md).
- **E2E with the scooter**: manual checklist in `.opencode/skills/dashq-verify`.

## Device verification

Unit/UI tests do not touch the scooter. For anything BLE-related, follow the
`dashq-verify` skill: tests -> build -> install -> crash check.
