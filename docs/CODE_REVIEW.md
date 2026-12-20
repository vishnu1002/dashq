# dashq - code review

Date: 2026-12-19
Scope: `app/dashq/phone` (MainActivity, DashNotificationListener, BleLink, core, UI)

Severity: **High** = can lose data or break a feature · **Medium** = wrong behavior
in an edge case or a resource leak · **Low** = polish/robustness.

Status: `Open` / `Fixed` / `Deferred`.

## Bugs

| ID | Sev | Area | Finding | Fix | Status |
| --- | --- | --- | --- | --- | --- |
| B1 | High | BLE writes | Writes from the 5s status loop, the 500ms caller repeat and the 1s nav repeat share one GATT. A second write while one is in flight returns `false` and is silently lost. | Serialize with a write queue drained by `onCharacteristicWrite`. | Fixed |
| B2 | High | Permissions | `POST_NOTIFICATIONS` is part of `requiredPermissions()`, so denying notifications blocks the BLE connect entirely. | Require only Bluetooth for connecting; ask for notifications separately. | Fixed |
| B3 | Medium | Repeats | Caller and navigation repeat runnables have no timeout. If a removal callback is missed they run forever (battery drain). | Stop after a stale interval and on listener disconnect. | Fixed |
| B4 | Medium | Text | Caller text and rider name are truncated by byte count, which can split a multibyte UTF-8 character. | Shared UTF-8-safe truncation helper with tests. | Fixed |
| B5 | Medium | Logging | Every frame appends to the log file synchronously on the UI/GATT thread. | Single-thread executor for file writes. | Fixed |
| B6 | Medium | GATT | Disconnect handling closes the field `gatt` instead of the callback's `g`, so a stale callback can close a newer connection. | Only act when `g == gatt`. | Fixed |
| B7 | - | Threading | Not a bug: `handleBytes` already posts its work to the UI thread, and writes now post to the main handler too. | - | Closed (not a bug) |
| B8 | Low | Scan | The 20s scan timeout runnable is not cancelled in `stopScan()`; it self-checks `scanning`, so it is harmless but untidy. | Remove callbacks in `stopScan()`. | Fixed |
| B9 | - | Connect | Not a bug: `connect()` clears `userDisconnected` whenever a device is actually found; with no device there is nothing to reconnect to. | - | Closed (not a bug) |
| B10 | Low | Nav logging | Every Google Maps update dumps all notification extras to logcat (~1/s). | Log only when the summary changes. | Fixed |
| B11 | Low | UI | The status chip can grow unbounded with long link text. | `maxLines = 1` + ellipsis. | Fixed |
| B12 | Low | UI | Navigation icons are text glyphs ("⌂", "⏱", "⚙") with no real content descriptions. | Add semantics/content descriptions (or vector icons). | Fixed |
| B13 | Low | UI | The screen can turn off while riding. | Keep the screen on while the dashboard is open. | Fixed |
| B14 | Low | Lifecycle | No foreground service yet, so Android can kill the process and stop recording. | Covered by M1 in the migration plan. | Fixed (M1) |

## Improvements

| ID | Area | Idea | Status |
| --- | --- | --- | --- |
| I1 | Core | Extract a pure `DashStateReducer` (frame -> UI state) so the mapping is unit-testable without Compose. | Deferred |
| I2 | BLE | Move link ownership into a foreground service (M1), UI observes it. | Deferred (M1) |
| I3 | Tests | Add golden-frame fixtures from real captures and replay them in tests. | Open |
| I4 | UI | Replace emoji glyphs with a tiny local vector icon set. | Deferred |
| I5 | Data | Deduplicate saved rides by `startedAt`. | Fixed |
| I6 | UI | Persist the selected tab across restarts. | Fixed |

## Test gaps found

| ID | Gap | Status |
| --- | --- | --- |
| T1 | `0x9D` cluster version frame not tested. | Fixed |
| T2 | `RideStateMachine`: elapsed time, zero-average, snapshot timestamps, second ride resetting bests, long-gap clamp. | Fixed |
| T3 | `RideHistoryStore`: corrupt file and duplicate appends. | Fixed |
| T4 | UTF-8 truncation helper. | Fixed |
| T5 | No Compose UI tests yet (needs `ui-test-junit4` + device/emulator). | Deferred |

Test count after the fixes: **71 JVM tests** (was 59).

## Notes

- Real cluster frames often fail the TVS checksum; dashq treats it as informational
  on purpose (the TVS app does the same).
- `0x11` lock/trunk bytes are displayed raw because they never changed in captures.
- Commands (lock/unlock/trunk/find-me) are not part of dashq; the iQube cluster
  ignored them in tests.
