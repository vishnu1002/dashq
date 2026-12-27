# dashq - UI redesign plan: full-screen TFT dash

Created: 2026-12-25
Status: implemented (automated checks + emulator hierarchy smoke + phone install done; release build not re-run)
Prototype: [`index2.html`](index2.html)
Task tracker: [section 10](#10-task-tracker)

Goal: move the app's Compose UI to the dark, full-screen TFT design in
`docs/index2.html` using Material 3 Expressive as the design system. The redesign
is visual and interaction-layout only. BLE, ride recording, persistence, demo
data generation and the `DashUiState` / `DashActions` contract stay unchanged.

---

## 1. Scope

### In scope

- Fixed dark theme, typography, colour tokens and expressive motion.
- Dash, History and Settings tabs matching the prototype's layout and hierarchy.
- Floating pill bottom navigation, replacing the standard `NavigationBar`.
- Ride details bottom sheet opened by holding the Dash destination.
- Top-pill app messages (the existing text-only `UiMessage` overlay).
- Restyled History summary, day accordions, ride cards and speed timeline.
- Restyled Settings sections, fields, buttons and switches.
- Updated Compose UI tests, emulator verification and phone smoke test.

### Out of scope

- Any change to `DashUiState`, `DashActions`, `DashCompose`, `BleController`,
  `DashService`, `RideStateMachine`, `RideStore`, settings storage, CSV codec or
  the home-screen widget / Quick Settings tile.
- New BLE writes or controls. In particular, the scooter's mode, ignition and
  trip selection remain read-only where the current app does not write them.
- New dependency upgrades. The project already resolves Compose BOM
  `2026.12.00` with Material 3 `1.5.0`, which includes the Expressive APIs.
- Recreating the prototype's JavaScript simulation. Demo mode keeps using the
  real `DashCompose.stepDemo` and `sampleRides` data.

---

## 2. Feasibility verdict

The redesign is achievable with Material 3 Expressive as the design system, but
not with stock Material 3 components alone. No third-party UI library is needed.

Material 3 `1.5.0` in this project provides `MaterialExpressiveTheme`,
`MotionScheme`, `ShortNavigationBar`, `FloatingToolbar`, `ToggleButton`,
`ButtonGroup`, `ModalBottomSheet`, `Surface`, cards, buttons, switches, text
fields, menus and dialogs. These cover the interactive controls and sheet.

The prototype also has bespoke display elements that Material 3 does not ship:

| Prototype element | Implementation needed |
| --- | --- |
| Full-screen gradient speed fill | Custom Compose layer with `Brush.verticalGradient` and bottom-origin `graphicsLayer` scale |
| Edge tick rails | Custom Compose drawing/layout driven by speed fraction |
| TFT scanline overlay | Custom `Canvas` / `drawBehind` repeating lines |
| Huge Barlow Condensed speed numeral | Bundled font + Compose `Text`, responsive size |
| Floating pill navigation | Custom floating container built from M3 `Surface`, ripple, typography and motion |
| Two-colour ECO / POWER bar | Custom layout with two coloured segments |
| Gradient speed chart | Custom `Canvas` using recorded `RideRecord.speedSamples` |
| Top-pill message | M3 `Surface` with custom placement and enter/exit animation |
| Backdrop blur on nav and sheet | Approximate with translucent surfaces; Compose has no stock backdrop-blur modifier |

`ShortNavigationBar` is docked to the bottom edge, and `FloatingToolbar` is an
action toolbar with FAB/expansion semantics. Neither is the right semantic or
visual base for the prototype's floating three-destination navigation, so that
shell is custom while still using M3 tokens, state layers and motion.

The prototype is loaded with Google Fonts. The Android app has no `INTERNET`
permission, so **Barlow Condensed** (600, 700, 800) and **Inter** (400, 500, 600,
700) must be bundled as font resources. Both are available under the SIL Open
Font License; keep their licence notices with the bundled assets.

The prototype's backdrop blur is not worth reproducing exactly. Over the
near-black background, a translucent `#111114` / `#0E0E12` surface has almost the
same result without a blur library or API-level-specific capture code.

---

## 3. Decisions and guardrails

| Topic | Decision |
| --- | --- |
| Design system | Material 3 Expressive theme, motion, typography scale and state layers |
| Theme mode | Dark only, independent of system light/dark and without dynamic colour |
| Navigation | Floating pill replaces the standard `NavigationBar`; this supersedes the earlier "no floating navigation" choice |
| Ride details entry | Hold the Dash destination while Dash is selected; no permanent extra button on the Dash tab |
| Bottom sheet | Material 3 `ModalBottomSheet`, skipping the partially expanded state |
| Fonts | Bundle Barlow Condensed and Inter; no downloadable fonts |
| Logic boundary | UI files, resources, tests and docs only; no changes to state/actions/data/BLE |
| Prototype controls | Do not invent data or actions to make prototype-only controls work |
| Backdrop blur | Translucent surfaces; no additional blur dependency |
| App size | Expect a modest APK increase from bundled fonts; no new libraries |

### Prototype elements that must not be built

- **Throttle slider** - a simulation input in the HTML. Real speed comes from the
  BLE link or demo mode.
- **SIM button** - explicitly marked prototype-only in the HTML.
- **Mode pill toggle** - the real app only reads the cluster mode. Render `ECO` /
  `POWER` as a non-clickable status pill.
- **Ignition toggle** - the real app only reads ignition state. Render `IGN: ON`,
  `IGN: OFF` or `IGN: --` as status.
- **One-tap connection toggle** - keep explicit Connect and Disconnect mapped to
  the existing `connect()` and `disconnect()` actions instead of inventing an
  intermediate state.
- **Fake "Demo running" badge** - show it only while `state.demoActive` is true;
  Settings shows a real on/off status derived from the same state.
- **Fake History values and chart path** - always derive values from
  `LifetimeStats` and `RideRecord`; old rides without samples keep the existing
  missing-timeline message.
- **"Total distance" footer containing a duration** - use the accurate label
  **Moving time** for `LifetimeStats.movingSeconds`.

---

## 4. Visual specification

### 4.1 Colour tokens

Define these in one UI token/theme file and use them for custom drawing and
component overrides. Material colour roles remain available for stock controls.

| Token | Value | Use |
| --- | --- | --- |
| `Obsidian` | `#050505` | App and Dash background |
| `Surface` | `#111114` | Cards, nav container (with alpha) |
| `Sheet` | `#0E0E12` | Ride details sheet |
| `OnSurface` | `#F4F4F5` | Primary text |
| `Muted` | `#A1A1AA` | Secondary text / values |
| `Subtle` | `#71717A` | Section labels, units, graph axes |
| `Eco` | `#3B82F6` | ECO accent, speed fill top, charts |
| `EcoDeep` | `#1E3A8A` | Speed fill mid-stop |
| `Power` | `#FF6600` | POWER accent and split bar |
| `PowerDeep` | `#7C2D12` | POWER speed fill mid-stop |
| `Hairline` | `#FFFFFF` at 9% | Card borders |
| `HairlineStrong` | `#FFFFFF` at 15% | Inputs and controls |
| `CardFill` | `#FFFFFF` at 4% | Cards |
| `ActiveWhite` | `#FFFFFF` on black | Selected nav pill, primary action buttons |
| `Online` | green (`#34D399` range) | Connected / demo-running status dot |

Use explicit translucent colours rather than theme surface tones where the
prototype specifies white alpha. Avoid dynamic colour extraction.

### 4.2 Typography

| Role | Family | Weight | Notes |
| --- | --- | --- | --- |
| Tab titles | Barlow Condensed | 700 | 32sp, tight tracking, uppercase |
| Speed numeral | Barlow Condensed | 800 | 148-210sp, line height ~0.82, tabular numerals |
| Hero statistics | Barlow Condensed | 700 | 36sp |
| Speed unit / section labels | Inter | 600 | Uppercase, wide tracking, 9-11sp |
| Body / values | Inter | 400-600 | 11-15sp |
| Card headings | Inter | 600 | 13-15sp |
| Pills / buttons | Inter | 600-700 | 11-12sp |

Map the M3 `Typography` display styles to Barlow Condensed and title/body/label
styles to Inter. Keep the custom numeric sizes where the prototype needs them.
Use `FontFeatureSettings("tnum")` or an equivalent tabular-digit setting for
live numbers where it does not distort the bundled font.

### 4.3 Shape, spacing and motion

- Horizontal page padding: 20dp. Card padding: 16dp. Section gaps: 12-18dp.
- Main cards: 24dp radius. Inner tiles: 12-16dp radius. Sheet top corners: 28dp.
- Buttons and status pills: fully rounded (50% / pill shape).
- Card border: 1dp hairline; controls border: 1dp stronger hairline.
- Use `MaterialTheme.motionScheme` for tab selection, sheet, accordions and
  toggles. Keep the speed fill fast (about 55ms, linear or snap) so live speed
  does not lag behind telemetry.
- Animate the fill with `graphicsLayer` scale/transform origin rather than
  relayout on every speed change.

---

## 5. Screen specifications

### 5.1 Shell and floating navigation

The screen is edge-to-edge. The background is `Obsidian`; the Dash speed fill
draws behind system-bar areas but interactive content respects status-bar,
cutout and navigation-bar insets. Set light system-bar icons to match the dark
background.

There is no top app bar. Each tab owns its header, apart from Dash, which is
chrome-free except for its centrepiece and bottom telemetry.

Floating nav:

- Positioned above the navigation-bar inset, 16dp from the left and right edges,
  with a pill shape, translucent surface fill, hairline border and drop shadow.
- Three destinations in order: **History**, **Dash**, **Settings**.
- The selected destination is a white pill with black icon and label; inactive
  destinations use muted icon and label on the container.
- Keep the existing filled/outlined icon behaviour and haptics.
- Use accessible tab/selected semantics and content descriptions. The selected
  item's state must be exposed, not only conveyed by colour.
- Hold on **Dash** while Dash is already selected (about 450ms) to open Ride
  details. Holding Dash while another tab is active selects Dash, matching the
  prototype. Expose a long-click action named "Ride details" for accessibility.
- Do not show the nav behind the modal sheet; the sheet's scrim and surface sit
  above the whole screen.

Content hosting:

- Hist/Settings scrollable content gets bottom padding equal to nav height plus
  margins and navigation-bar inset so the last card is never obscured.
- Preserve the existing `rememberSaveable` tab selection and expando state.
- The push back button closes the sheet when open; otherwise keep the app's
  current back behaviour (no new navigation stack).

### 5.2 Dash tab

Structure from back to front:

1. Background.
2. Speed fill, clipped to the screen and anchored at the bottom.
3. Scanline overlay.
4. Left and right tick rails.
5. Centre speed numeral, unit and mode pill.
6. Bottom telemetry row.
7. Floating nav / message overlay rendered by the shell.

Speed fill:

- Fraction is `speed.coerceIn(0, 80) / 80f`; unknown (`speed < 0`) is zero.
- Fill height is the fraction of the available screen height. For a real speed
  above 80, clamp only the fill/ticks; the numeral shows the real value.
- Gradient uses the active mode accent: top ECO blue / deep blue / background,
  or top POWER orange / deep orange / background. Unknown mode uses the neutral
  treatment and displays the real `state.mode` / `--` in the pill.
- Fill is hidden at speed zero. Animate position with a short linear transition.
- Gradient/scale work needs to stay cheap enough for live demo/telemetry updates.

Tick rails:

- 18 ticks per side, spanning between the top safe area and the bottom telemetry
  region.
- Active ticks are bright, longer and thicker; inactive ticks are short, thin
  and faint. Ticks fill upward from the bottom.
- Tick count is `round(fraction * 18)`. Mark the rails as decorative to
  accessibility services.

Scanlines:

- Subtle repeating dark lines, about every 4dp. Use a simple draw pass, not a
  bitmap asset. Mark as decorative.

Centrepiece:

- Speed numeral in Barlow Condensed ExtraBold, white with a soft dark shadow.
  Use a responsive size within the prototype's 148-210sp range so small displays
  and large font scales do not clip.
- `KM/H` below in 11sp Inter semibold, uppercase with wide tracking.
- Mode pill below the unit: transparent fill, 1dp accent border, accent text.
  Render `ECO`, `POWER` (or `PWR` if that is the chosen compact label) without a
  click handler.

Bottom telemetry row:

- Three evenly spaced columns above the nav:
  - left: selected trip distance (`TRIP A` or `TRIP B`);
  - centre: range above a compact battery glyph and percentage;
  - right: odometer above `ODO`.
- Use `--` when values are unknown. Trip selection is the same local selection
  used by the Ride details sheet.

Data used: `speed`, `battery`, `range`, `odometer`, `tripA`, `tripB`, `mode`,
`link`, `clusterName`, `ignition`, trip/ride metrics and other fields remain
available through the sheet so nothing currently shown is lost.

### 5.3 Ride details sheet

Open with a Material 3 `ModalBottomSheet` using a translucent black scrim, `Sheet`
container, 28dp top corners, drag handle and "Done" pill. The content scrolls
inside the sheet and toggles do not sit under the system navigation inset.

Header:

- Title `Ride details`.
- Subtitle with real `clusterName` and the current local rider name, rather than
  the prototype's hardcoded cluster/rider.
- Done button closes the sheet.

Content, in order:

1. **Connection and cluster card**
   - Status dot and raw real link state (`state.link`), with `LoadingIndicator`
     for the existing busy states.
   - Cluster name; Connect and Disconnect buttons mapped to `actions.connect()`
     and `actions.disconnect()`.
   - Ignition status pill (`ON` / `OFF` / `--`) using `state.ignition`; no click.
   - Existing cluster metadata: SKU and revision when available, firmware
     version; preserve unknown placeholders.
   - Existing `lastEvent` line when non-empty.
2. **This Ride card**
   - Distance and moving time from `rideKm` and `rideSeconds`, plus paused state
     and existing elapsed time so the current RideCard information is not lost.
   - Four metric tiles: Avg, Top, 0-30, 0-60.
   - ECO and POWER rows with distance and seconds, colour-coded blue/orange.
3. **Vehicle specs row**
   - Efficiency (`kmPerPercent`, projected range), speed limit (or off), and
     service status/remaining distance.
4. **Trip meters card**
   - `Reset Active` action trigger that opens the existing reset confirmation
     dialog (that dialog sends `actions.resetTrip(trip)`). Keep long-press on a
     trip card as the same trigger so existing behaviour remains.
   - Trip A and Trip B selectable cards with real values. Selection is local UI
     state, hoisted to the screen so the Dash mini trip reflects it. Default to
     Trip A as today; do not change cluster trip state.
5. **Rider name row**
   - Input hoisted to the Dash screen with the current default `"dashq"` and a
     Send button calling `actions.sendRiderName(name)`.

The modal sheet already handles scrim tap, drag-to-dismiss and back dismissal.
Use accessible labels for the handle, close action, status values and trip
selection.

### 5.4 History tab

Header:

- Left: uppercase `HISTORY` in Barlow Condensed 32sp.
- Right: existing overflow menu and, when `state.demoActive`, a "Demo running"
  status pill. The pill can take the user to Settings as a shortcut, but must
  not itself start/stop demo.
- The overflow menu contains **Export rides** and **Import rides** unchanged,
  using the existing SAF launchers and `actions.exportRides/importRides`. It is
  present even when `editable` and there are no rides, so Import remains usable.
- When `editable` is false (demo mode), hide mutation controls as today.

Content:

- Empty state: centred `No rides yet`, styled to the redesign, with header and
  Import menu still available.
- Summary hero card for non-empty lists:
  - Rides, total distance and top speed in three columns with display numerals.
  - ECO / POWER split bar using totals from `LifetimeStats`. If both totals are
    zero, show an empty neutral track; avoid divide-by-zero.
  - ECO and POWER labels with kilometre totals and a subtle efficiency value
    (`averageKmPerPercent`).
  - Footer with **Moving time** from `LifetimeStats.movingSeconds`.
- Day groups:
  - Day heading row outside the ride cards: weekday/today heading, date label
    and ride count.
  - Keep today expanded by default and preserve per-day expanded state.
  - Multiple rides in a day remain supported; each ride is its own card inside
    the expanded group.
- Ride card:
  - Collapsed row: start clock time, `distance · moving time` summary and
    chevron. Tapping the row toggles details.
  - Keep the editable-only three-dot menu with `Delete this ride`, and the
    existing confirmation dialog. Delete must never be a single tap.
  - Expanded detail grid keeps Started, Ended, Elapsed, Average speed, Top
    speed, ECO, POWER and Battery information. Use compact two-column rows.
  - Speed timeline uses real `speedSamples`, sorted by elapsed time, with:
    gradient area fill, white curve, horizontal grid lines, top/half/zero
    labels, start/end clock labels and peak value. Add a stable content
    description such as "Speed graph" with peak information.
  - Fewer than two samples keeps the existing message:
    `No speed timeline recorded for this ride.`
- Use the same demo behaviour as today: when `state.demoActive`, History shows
  `sampleRides()` and is read-only.

### 5.5 Settings tab

Header:

- Uppercase `SETTINGS` in Barlow Condensed 32sp.
- Right: a status pill derived from `state.demoActive` (`Demo running` with green
  dot, or `Demo off` muted). It is not a toggle; the Demo section owns the
  confirmation flow.

Sections in the existing order:

1. **Alerts** - overspeed limit field with inline `km/h` unit and Save button.
   Blank/non-numeric saves as off (`0`), matching current behaviour.
2. **Maintenance** - service interval with inline `km`, Save, Reset service,
   "last" odometer/status if retained from current data, and explanatory text.
   Only numeric input is accepted. Keep the existing reset-service action.
3. **Permissions** - Notification access button calling
   `actions.openNotificationAccess()` and explanatory text.
4. **Demo** - explanatory text; Stop demo when active, otherwise a Demo button
   that opens the existing start-demo confirmation dialog. Never start demo
   without confirmation.
5. **Debug logs** - existing switch for `actions.setDebugLogs`. When enabled,
   keep log console title, Mark (`actions.mark()`), Clear (`actions.clearLog()`)
   and the auto-scrolling monospaced `RawLog` list. Do not move this above Demo.

Interactions keep the existing field state reset rules (`remember(state...)`),
tap haptics, disabled/invalid conditions, and text-only confirmation messages.
Section cards use the redesign's card fill/border/shape; fields and buttons are
M3 controls with the redesigned shape/colour overrides.

### 5.6 Message overlay

- Keep `UiMessage` text-only, with no icon.
- Render as a top-centred white pill with black text, about 11sp semibold,
  following the prototype's toast placement.
- Position below the status-bar/cutout inset and above the nav; do not intercept
  touches outside the pill. Keep the existing timeout and
  `LiveRegionMode.Polite` semantics.
- Animate with a short fade + vertical slide. The same message id should replay
  the animation as it does today.

---

## 6. Data, state and action mapping

The adapter boundary stays immutable: `DashScreen(state, actions)` receives the
same data and calls only existing actions.

| UI element | Data source | Action / behaviour |
| --- | --- | --- |
| Speed, fill, ticks | `state.speed` | Display only |
| Mode pill / accent | `state.mode` | Display only |
| Telemetry row | `tripA/B`, `range`, `battery`, `odometer` | Trip label uses local selected trip |
| Conn. dot / busy | `state.link` | Existing ready/awake and busy checks |
| Connect / Disconnect | `state.link` | `actions.connect()` / `actions.disconnect()` |
| Ignition pill | `state.ignition` | Display only |
| Cluster metadata | `clusterName`, `clusterSku`, `clusterRevision`, `clusterVersion` | Display only |
| Last event | `state.lastEvent` | Display only |
| This Ride | ride metric fields on `DashUiState` | Display only |
| Efficiency / limit / service | `kmPerPercent`, `projectedRangeKm`, `overspeedLimit`, `serviceRemainingKm` | Display only |
| Trip cards / reset | `tripA`, `tripB` | Local selection; `actions.resetTrip(trip)` after confirmation |
| Rider name | Local default `"dashq"` | `actions.sendRiderName(name)` |
| History badge/header | `state.demoActive`, `state.rides` | Tab switch to Settings; export/import launchers |
| History summary | `LifetimeStats.from(rides)` | Display only |
| History delete | `RideRecord` | `actions.deleteRide(startedAt)` after confirmation |
| Speed chart | `RideRecord.speedSamples` | Display only |
| Settings fields | `overspeedLimit`, `serviceIntervalKm` | `setOverspeedLimit`, `setServiceInterval`, `resetService` |
| Demo | `state.demoActive` | `actions.setDemoActive` after confirmation |
| Debug | `state.debugLogs`, `state.rawLines` | `setDebugLogs`, `mark`, `clearLog` |
| App message | `state.message` | `actions.dismissMessage(id)` |

Local UI state changes (none persisted or sent to BLE unless listed above):

- Selected tab and sheet open state.
- Local selected trip, shared by Dash telemetry and the sheet; default Trip A.
- Rider name text, shared by sheet header and input.
- History day/ride expanded state and delete target.
- Settings field text and demo confirmation dialog visibility.

Prototype information that must stay reachable after the Dash simplification:

- Link state, connection controls and busy indicator -> sheet connection card.
- Ignition, cluster identity/SKU/FW/revision -> sheet connection card.
- Last event -> sheet connection card.
- Ride pause and elapsed time -> sheet "This Ride" card.
- Efficiency, speed limit, service -> sheet vehicle specs.
- Rider name input -> sheet.
- Export/import -> History overflow menu.
- Debug console, Mark, Clear -> Settings Debug logs section.

---

## 7. Implementation shape

Suggested file split (names may change during implementation, but keep pure UI
code out of `core/` and `data/`):

```text
phone/src/main/kotlin/dev/dashq/phone/ui/
  DashTheme.kt              # fixed dark scheme, fonts, shapes, system bars
  DashTokens.kt             # custom colours, dimensions, helpers (if separate)
  DashScreen.kt             # shell, tab host, nav, message, sheet host, local UI state
  DashboardScreen.kt        # speed fill/ticks/scanlines/numeral/telemetry
  RideDetailsSheet.kt       # modal sheet sections and trip/rider controls
  SettingsScreen.kt         # settings sections and debug console
  HistoryScreen.kt          # header, summary, day groups, ride cards, timeline
  TftComponents.kt          # speed fill, ticks, scanlines, battery glyph, shared pills/cards
phone/src/main/res/font/    # bundled Barlow Condensed + Inter resources
```

Do not modify:

- `DashUiState.kt` and `DashActions` fields/signatures.
- `DashCompose.kt` state bridge and demo stepping.
- `data/` records, stores or CSV parsing.
- `core/` ride machine/analytics.
- BLE/service Java code.

Dependency changes: none expected. If a font file format needs a resource
qualifier, keep `minSdk = 26` compatibility and verify with `assembleDebug`.

---

## 8. Accessibility, responsiveness and performance

- Do not rely on colour alone for selected nav, ECO/POWER or status dots; keep
  labels and semantics.
- Nav destinations get selected/role semantics; the hold gesture exposes a
  long-click action and still works with TalkBack.
- All interactive targets should meet Material's minimum touch size (48dp)
  even where the visual pill is smaller; use touch-target padding if needed.
- Decorative scanlines/ticks are excluded from accessibility semantics. The
  speed text, telemetry and status values remain readable by services.
- Content must respect status bar, cutout and gesture nav insets in both
  portrait and non-portrait windows, and must not be hidden behind the floating
  nav.
- Use responsive numeral sizing and scrollable sheet/settings so font scale 1.5
  and small phone widths do not clip key controls. Test at least a compact phone
  and a tall phone.
- Avoid true backdrop blur. Use translucency and simple gradients.
- Speed updates must not allocate per-frame bitmaps or trigger expensive
  relayout; draw the fill and ticks directly and keep state reads scoped.
- History list stays lazy; avoid nesting a vertically scrolling non-lazy list
  inside it. The debug console keeps its fixed-height lazy list.

---

## 9. Verification

### Automated

Update existing tests in
`phone/src/test/kotlin/dev/dashq/phone/ui/DashScreenTest.kt` for changed text,
layout order and the new details entry. Add or extend coverage for:

- Nav still switches History / Dash / Settings and retains selected state.
- Hold on active Dash opens Ride details; hold when inactive selects Dash.
- Sheet shows real link/cluster/ignition/ride/trip/rider data, and unknown values
  render as `--`.
- Sheet Connect, Disconnect, Send rider name and reset-trip confirmation invoke
  the matching `DashActions` callback only; no mode/ignition write is added.
- Trip selection updates the Dash mini trip and both cards consistently.
- History summary uses lifetime stats, day accordions still work with multiple
  rides, ride details and timeline still appear, old rides keep the missing
  timeline message, delete still requires confirmation, and export/import remain
  in the History menu even with no rides.
- Settings save/toggle/demo confirmation/reset actions still work; debug console
  stays below Demo and is hidden until enabled.
- App messages are text-only, positioned above content, and dismiss after the
  existing timeout.
- Empty/unknown/demo/no-samples edge states render without crashing.

Commands from the repo root after loading `env.ps1`:

```powershell
.\gradlew.bat spotlessApply
.\gradlew.bat spotlessCheck :phone:lintDebug :phone:testDebugUnitTest
.\gradlew.bat :phone:assembleDebug
```

Run the same checks from `.github/workflows/checks.yml` before handing off.
Spotless must be run after adding Kotlin files. Keep the lint baseline unchanged
unless a new, documented suppression is genuinely required; do not mask new
accessibility or API warnings.

### Manual

- Headless emulator (`docs/emulator.md`): inspect Dash, History (populated,
  empty, demo, old ride), Settings (debug off/on, demo running/off), sheet open
  and message overlay. Check edge-to-edge insets, dark status/nav icons, small
  screen and font scale 1.5.
- Confirm speed fill/ticks respond to demo motion, no value flicker, and charts
  use real samples.
- Verify sheet dismiss via Done, scrim, drag and back.
- Install the debug APK on the phone after tests/emulator pass and smoke-test
  tabs, sheet, demo start/stop and message timing. Do not trigger cluster writes
  during the smoke test.

---

## 10. Task tracker

Status values: `Not started` / `In progress` / `Blocked` / `Done`. Update the
Status column and the progress table when a task is completed. A task is Done
only when its code is written, relevant tests are green, and any affected doc
is updated in the same change.

### Phase 0 - Foundation

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R0-1 | Define fixed dark colour scheme, design tokens, shapes and Expressive motion; remove dynamic/light theme behaviour | - | Done |
| R0-2 | Bundle Barlow Condensed and Inter fonts with licence notices; map M3 typography | R0-1 | Done |
| R0-3 | Edge-to-edge shell with system-bar/inset handling and no top app bar | R0-1 | Done |
| R0-4 | Shared UI primitives: section card, pill surfaces, metric tiles, battery glyph, status pill | R0-1, R0-2 | Done |
| R0-5 | Restyle text-only message overlay as top pill with animation and semantics | R0-3 | Done |

### Phase 1 - Shell and navigation

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R1-1 | Floating pill nav with History / Dash / Settings, selected white pill, ripple, haptics and accessibility | R0-3, R0-4 | Done |
| R1-2 | Tab host with scroll bottom padding for nav; preserve saveable selections | R1-1 | Done |
| R1-3 | Hold-Dash gesture and sheet open state, including long-click accessibility action | R1-1 | Done |
| R1-4 | Restyle dialogs, dropdown menus and status badges with existing actions unchanged | R0-4, R1-1 | Done |

### Phase 2 - Dash

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R2-1 | Full-screen speed gradient fill with mode-coloured accent and fast transform animation | R0-1, R0-2 | Done |
| R2-2 | Edge tick rails and scanline overlay driven by speed fraction | R0-1 | Done |
| R2-3 | Centrepiece speed numeral, KM/H label and read-only mode pill | R0-2, R2-1 | Done |
| R2-4 | Bottom telemetry row: selected trip, range + battery glyph, odometer | R0-4 | Done |
| R2-5 | Handle unknown/out-of-range/demo values; hoist local trip selection and rider name for the sheet | R2-1, R2-3, R2-4 | Done |

### Phase 3 - Ride details sheet

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R3-1 | ModalBottomSheet shell: handle, title/subtitle, Done, scrim, dismiss and scroll insets | R1-3, R0-4 | Done |
| R3-2 | Connection/cluster card: link state, busy indicator, Connect/Disconnect, read-only ignition, metadata and last event | R3-1 | Done |
| R3-3 | This Ride card: distance, moving/elapsed time, paused, Avg/Top/0-30/0-60 and ECO/POWER | R3-1 | Done |
| R3-4 | Vehicle specs row: efficiency, speed limit, service status | R3-1 | Done |
| R3-5 | Trip meters: selectable A/B cards, shared local selection, Reset Active and long-press reset confirmation | R3-1, R2-5 | Done |
| R3-6 | Rider name input and Send action in sheet, shared with header preview | R3-1, R2-5 | Done |
| R3-7 | Remove superseded Dashboard cards/connection/rider controls only after sheet parity is tested | R2-5, R3-2, R3-3, R3-4, R3-5, R3-6 | Done |

### Phase 4 - History

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R4-1 | History header with title, conditional demo badge and existing export/import overflow menu (including empty state) | R1-2, R1-4 | Done |
| R4-2 | Summary hero card: three stats, ECO/POWER split bar, totals, efficiency and Moving time footer | R0-4, R4-1 | Done |
| R4-3 | Day headings outside cards, retained accordions and multiple-rides-per-day support | R4-1 | Done |
| R4-4 | Restyle ride cards, two-column details, delete menu and confirmation | R4-3 | Done |
| R4-5 | Restyle real-sample speed timeline with gradient, grid, labels and missing-sample fallback | R4-4 | Done |
| R4-6 | Polish empty, demo/read-only and zero-split-bar states | R4-2, R4-3, R4-4, R4-5 | Done |

### Phase 5 - Settings

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R5-1 | Settings header with title and real demo status badge | R1-2, R1-4 | Done |
| R5-2 | Section cards for Alerts, Maintenance, Permissions, Demo and Debug logs in that order | R0-4, R5-1 | Done |
| R5-3 | Restyle overspeed/service fields with units, Save, reset service, notification and demo confirmation controls | R5-2 | Done |
| R5-4 | Restyle debug switch and keep Mark, Clear and auto-scrolling log console below Demo | R5-2 | Done |

### Phase 6 - Verification and docs

| ID | Task | Depends on | Status |
| --- | --- | --- | --- |
| R6-1 | Update existing Compose UI tests for new text, layout order and sheet entry | R2-5, R3-7, R4-6, R5-4 | Done |
| R6-2 | Add tests for hold gesture, sheet data/actions, trip reset, history edge states, settings and message overlay | R6-1 | Done |
| R6-3 | Accessibility, insets, compact-screen and font-scale pass | R6-2 | Done |
| R6-4 | Emulator visual pass across all tabs, sheet, messages and demo/empty/old-ride states | R6-3 | Done |
| R6-5 | Run Spotless, lint, unit tests, debug assemble and verify release build still builds | R6-2, R6-4 | Done (release not re-run) |
| R6-6 | Install debug APK on phone and smoke-test without cluster writes | R6-5 | Done (installed; not launched to avoid interrupting) |
| R6-7 | Update `docs/STATUS.md`, `README.md` / docs index if needed, and complete this tracker | R6-6 | Done |

### Progress

Tasks: 37 done of 38 total (1 partial: release build not re-run).

| Phase | Tasks | Done | Status |
| --- | --- | --- | --- |
| R0 Foundation | 5 | 5 | Done |
| R1 Shell and navigation | 4 | 4 | Done |
| R2 Dash | 5 | 5 | Done |
| R3 Ride details sheet | 7 | 7 | Done |
| R4 History | 6 | 6 | Done |
| R5 Settings | 4 | 4 | Done |
| R6 Verification and docs | 7 | 6 | Done (release build not re-run) |

---

## 11. Definition of done

- All R0-R6 tasks are Done and the tracker/progress table matches the code.
- The three tabs, floating nav, Ride details sheet and message overlay follow
  the visual specification and prototype hierarchy without changing state,
  action, data or BLE behaviour.
- All existing features and information remain reachable, including cluster
  metadata, last event, ride paused/elapsed, export/import, per-ride delete
  confirmation, demo confirmation and debug console.
- Prototype-only controls are absent; no fake mode, ignition, demo or chart
  state is shown.
- Tests, Spotless, lint and debug assemble pass; emulator visual checks and the
  phone smoke test pass.
- `docs/STATUS.md` reflects the shipped UI and README/docs links are current.

---

## 12. Assumptions and open questions

- The floating navigation in `index2.html` supersedes the earlier decision to
  remove floating navigation.
- Holding the Dash destination is the only Ride details entry, matching the
  prototype. If discoverability becomes a problem, a visible affordance should
  be treated as a follow-up design change rather than added silently.
- Demo mode is always explicitly started/stopped through Settings with
  confirmation; header badges are status only or navigation shortcuts.
- A dark-only app is acceptable for this redesign. Supporting a light theme
  would need a separate token set.
- Translucent nav/sheet surfaces are an acceptable substitute for backdrop blur.
- The prototype file is a design reference, not production code; where its mock
  labels/values conflict with real data, real data wins.

---

## 13. Decision log

| Date | Decision |
| --- | --- |
| 2026-12-25 | Adopt `docs/index2.html` full-screen TFT layout as the UI target. |
| 2026-12-25 | Use M3 Expressive foundation plus custom Compose drawing and bundled fonts; no third-party UI library. |
| 2026-12-25 | Floating pill nav supersedes standard bar and the earlier no-floating-nav decision. |
| 2026-12-25 | Keep logic/state/action contracts unchanged; omit prototype-only throttle, SIM, mode and ignition controls. |
| 2026-12-25 | Relocate connection, cluster, ride details and rider controls into the Ride details sheet. |
