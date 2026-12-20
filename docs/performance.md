# Compose performance audit

Last updated: 2026-12-20

Scope: the Compose UI in `phone/src/main/kotlin/dev/dashq/phone/ui` and the
`BleController` -> `DashCompose` state path. Method: the
`jetpack-compose-performance` skill checklist (state/stability, layouts, lazy
layouts, animation, effects/threading, graphics, modifier nodes).

Note: no Macrobenchmark module exists yet, so these changes are driven by the
skill guidance and covered by behavior tests, not by frame-time measurements.
The release build is minified, which is the right build for any future profile.

## Findings

| ID | Area | Finding | Severity | Fix | Status |
| --- | --- | --- | --- | --- | --- |
| P1 | State | Each BLE frame caused 3-4 separate `DashUiState` copies (`applyFrame`, `applyRide`, `setRangeInsight`, raw), invalidating readers repeatedly. | High | One `applyFrame(frame, ride, kmPerPercent, projectedRange)` update per frame. | Fixed |
| P2 | State | Raw log lines were copied and retained (200-line list) at ~5 Hz even when the log console was hidden. | Medium | Raw capture is skipped unless debug logs are enabled; the file log still keeps everything. | Fixed |
| P3 | Lazy | Raw log used `items(List<String>)` with no key or contentType. | Medium | `RawLine(id, text)` with `key = id` and `contentType`. | Fixed |
| P4 | Lazy | History used `items(rides.asReversed())`: unstable identity, a new list per recomposition, and `LocalContext` read inside every item. | Medium | Stable `key = startedAt`, `contentType`, `remember`ed reversed list, `Context` hoisted. | Fixed |
| P5 | Threading | Widget preferences and `RemoteViews` were rebuilt every second on the main thread. | Medium | Throttled to once per 5 s. | Fixed |
| P6 | State | `DashCompose` is a single state object, so one frame still invalidates everything that reads it. | Low | Deferred: 5 Hz is low and composables are cheap; split into section states only after a real profile. | Deferred |
| P7 | Threading | File log writes ran on the UI/GATT thread. | Medium | Single-thread executor (done in an earlier change). | Fixed |
| P8 | Effects | `SettingsContent` uses `remember(value)` for its text fields. | Low | Acceptable: it is a form, not a hot path. | Accepted |
| P9 | Baseline | No baseline profile or Macrobenchmark. | Low | Needs a release device run; keep as a follow-up. | Deferred |

## What did not need changing

- `LaunchedEffect(lines.size)` for the raw-log auto-scroll is a legitimate effect.
- `remember` in `HistoryContent` for `LifetimeStats` and the reversed list is keyed correctly.
- No backwards writes, no `onGloballyPositioned`-based layout, no decorative Canvas nodes,
  no `Modifier.composed`, no per-item flow collection.
- The navigation and stat cards are small non-lazy collections, so `Row`/`Column` is correct.

## Next steps

1. Add Macrobenchmark + a baseline profile once release signing is set up.
2. Profile the dashboard with Perfetto (the `android-profiler` skill) and only then
   decide whether the single-state split (P6) is worth the refactor.
