# dashq - feature status

Last updated: 2026-12-30

> Keep this file current: when a feature or bug is completed, update it in the same
> change (see `AGENTS.md` -> Keeping docs current).

Legend: **DONE** = implemented and seen working on the iQube · **EXPERIMENTAL** =
implemented but unverified or partially working · **TODO** = planned · **NO** =
not possible with what we know.

This version consolidates a full audit of the decompiled TVS Connect app
(`work\jadx-tvs\sources`) across three areas: cluster → phone frames, phone → cluster
writes, and phone-side local features.

---

## 1. Implemented

### BLE connection

| Feature | Status | Notes |
| --- | --- | --- |
| Direct GATT connection to the cluster | DONE | Service `5456534D-...`, notify on `5354`, write on `5352` |
| Bond handling | DONE | Uses the OS bond; pairs on first connect if needed |
| Auto-connect after a drop | DONE | Falls back to Android `autoConnect` when ignition cycles the link |
| Re-subscribe on every connection | DONE | CCC descriptor written again after each reconnect |
| Foreground service owns the link | DONE | `DashService`, keeps BLE alive in the background |
| Quick Settings tile | DONE | Connect / disconnect from the shade |

### Telemetry (read from cluster)

| Frame | Data | Status |
| --- | --- | --- |
| `0x10` | Speed, odometer, ride mode, ignition bit, trip, trip mode | DONE |
| `0x13` | Battery %, D2E / range | DONE |
| `0x19` | Trip A / Trip B distance, selected trip | DONE |
| `0x6D` | SKU id, BLE part revision | DONE |
| `0x9D` | Cluster software version | DONE |
| `0x7D` | Cluster / device name (`TVSiQUBE...`) | DONE (not parsed by TVS at all) |
| `0x11` | b4, DND, call mute, lock byte, trunk byte, call state | DONE (raw; semantics unconfirmed) |
| checksum | `255 - sum(bytes[0..17]) % 256` | Flagged only; real cluster frames often fail it |

### UI

- Dark full-screen TFT redesign (Material 3 Expressive): fixed obsidian theme, bundled Barlow Condensed/Inter fonts, edge-to-edge layout.
- Adaptive navy/sky app icon and dark launch/splash theme.
- History and Settings use a compact 48dp frosted-glass Material 3 top app bar (Haze blur, noise and dark tint) that extends behind the system status bar and overlays scrolling content, with an 18sp Barlow title and overflow/status actions on the right.
- Dash tab: full-screen speed fill, scanline overlay, edge tick rails, large speed numeral with mode pill, and bottom telemetry row (selected trip, range + battery, odometer). The system status bar is hidden on the Dash tab for an immersive full-screen view.
- Floating pill navigation: History - Dash - Settings, selected white pill, haptics. Hold Dash (when selected) to open Ride details; holding Dash from another tab selects Dash.
- Ride details sheet (ModalBottomSheet): centered connection status with loading indicator and no trailing ellipsis, a full-width pill-shaped Connect/Disconnect button below the trip section that also cancels a connection attempt, This Ride metrics (including paused/elapsed), efficiency/speed limit/service, and trip A/B selection using a Material single-choice segmented button with selected check indicator + reset confirmation. Trip A/B update from `0x10` (active trip) and `0x19`, and the last known meters are saved across restarts when the link ends.
- Text-only in-app messages (top pill, no icon): BLE confirmations and errors show while the app is visible and stay silent in the background; connection state and alerts use the dashboard/notifications.
- Settings order: Alerts, Maintenance, Rider name, Permissions, Demo, then Debug logs (with log console when enabled). Permission rows show Bluetooth, notification and notification-access status, refreshed on resume.
- Raw frame log with auto-scroll, Clear log and Mark buttons.
- Persistent log file: `Android/data/dev.dashq.phone/files/logs/dashq-*.log`.

### Writes to the cluster

| Feature | Status | Notes |
| --- | --- | --- |
| Phone status heartbeat `5B 4A` every 5s | DONE | Required for the cluster to stream telemetry |
| Rider name `5B 52` | DONE | Shown briefly on the cluster welcome screen |
| Caller info `5B 43` | EXPERIMENTAL | Extracted to `CallerPacket`; single `5B 43 <utf8 max 17B>` packet repeated every 500ms (replaced older `5B 43 02`/`01` 2s format in `32e26aad` — verify on scooter) |

### Navigation (EXPERIMENTAL)

- Reads the Google Maps navigation notification and sends `5A 4E` control + `5B 4F` text every second.
- HUD stays on the cluster; instruction and ETA work.
- Distance only when Google Maps includes it in the instruction text; pictogram mapping unverified.

### Ride data, analytics and widgets

| Feature | Status | Notes |
| --- | --- | --- |
| Ride metrics in the UI | DONE | Distance, moving/elapsed time, avg, top, 0-30, 0-60, ECO/POWER km and time, paused chip |
| Range / efficiency analytics | DONE | km per %, projected full-charge range from DTE |
| Ride recording + history | DONE | Per-ride record, day accordions (today open), per-ride details, delete from ride menu with confirmation; no clear all |
| Ride speed timeline | DONE (new rides) | 5 s speed samples stored with the ride; chart in ride details. Older rides have no samples |
| CSV export / import | DONE | Through the History top-right menu and system document picker; includes speed samples, imports old 10-column files |
| Lifetime stats | DONE | Rides, distance, top, moving time, ECO/POWER, average km/% |
| Home-screen widget | DONE | Speed, battery, range, link state |
| Quick Settings tile | DONE | Connect / disconnect in the background |

### Tests

JVM unit tests plus Robolectric Compose UI tests cover the frame parser, packets, ride state, history, settings and History UI.
Run with `.\gradlew.bat :phone:testDebugUnitTest`.

---

## 2. Partially working

| Item | Problem |
| --- | --- |
| Turn-by-turn navigation | Distance often 0 (not in the notification), arrow mapping unverified |
| Lock / trunk bytes (`0x11` b11/b12) | Parsed but never consumed by TVS; never changed in our captures |
| Reconnect UX | Automatic reconnect exists; manual Connect / Disconnect buttons are in Ride details |

---

## 3. Active implementation list

Ranked easy → medium. Excludes #18 (SMS sender), #23 (mobile number/DOB) and all
conditional items, per project decision on 2026-12-19. Numbers keep the original
research ids.

### Easy

| Rank | # | Feature | What it does | Depends on |
| --- | --- | --- | --- | --- |
| E11 | 19 | Parking location text | Send the parked address to the cluster (`5B 5C`) | location permission |
| E12 | 21 | Custom text / destination reached | Short text lines to the cluster (`5B 4C`, `5B 63`) | cluster write |

### Medium

| Rank | # | Feature | What it does | Depends on |
| --- | --- | --- | --- | --- |
| M6 | 16 | Local geofence alerts | Enter/exit alerts from phone GPS | location permission |
| M7 | 17 | Crash / fall detection | Impact detection, countdown, local notify or dialer | accelerometer |
| M8 | 20 | Climate/weather text | Short weather text to cluster (`5B 5D`) | weather source |
| M9 | 22 | Trip reset / select | Reset or switch Trip A/B from the app (`5A F1`) | cluster write, medium risk |

Completed and moved to section 1: E1-E10, M1-M5.

### Recommended build order

```
E11 -> E12 -> M6 -> M7 -> M8 -> M9
```

Ride capture with the scooter is still pending; it settles Trip B's offset and the
`0x10` bit meanings.

### Removed from the active list

- #18 SMS sender (not wanted)
- #23 Mobile number / DOB (not wanted)
- All conditional items below (not wanted)

### Conditional (documented only, not planned)

| Feature | Channel | Why it stays conditional |
| --- | --- | --- |
| Digital docs transfer | `5A 53` / `5A 55` | Complex ACK/resume protocol; can leave a stuck doc screen |
| Wallpaper (slot 6) | `5A 53` / `5A 55` | Same channel, larger image |
| Follow-me headlamp timer | `5B 73` id 18 | Changes vehicle behavior, battery drain |
| Idle start-stop timer | `5B 73` id 9 | Changes vehicle behavior |
| Music metadata | `5B 60-65` | Packets accepted but no cluster display in tests |
| TSL / indicators | `5A F1` | Safety-critical, hard-coded for another bike |
| Wear OS companion | Wear Data Layer | Extra module |
| HUD output | proprietary SDK | Extra hardware |

Also not pursued: **vehicle mode** (no-op), **news/cricket/football** (internet),
**social-media notifications** (`5B 9C`, low value), **DND/mute forwarding** (U388-only).

---

## 4. Won't work (based on tests or code)

| Feature | Why |
| --- | --- |
| Lock / unlock / trunk / find-me commands | Written successfully, but the iQube never acted or challenged |
| Music display on the iQube cluster | Packets exist, but no iQube music sender/display path; real test showed nothing |
| Profile picture transfer | Explicitly excluded for iQube (`nonCallerImageSyncBikeTypes`, `initProfilePic` returns early) |
| VIN packet | `returnVIN` has no caller anywhere |
| DND / mute state | `sendValidDataPackets` is U388-only; the iQube call path ignores DND |
| Call accept/reject state | No call-state byte for U829-family `5B 4A` packets |
| Vehicle mode | No-op in the provider |
| Cluster theme / dark mode from the phone | No command exists; `clusterTheme` only travels with weather/traffic |
| Full theme change via wallpaper | Wallpaper is one image slot; layout/colors do not change |
| Live tracking, ride history, subscription status | Server-side data |
| Charging status, regen, battery health, energy consumed | No local signal; TVS gets these from the server |
| Paid/subscription feature unlock | Requires server authorization |
| Vehicle GPS from the cluster | Location comes from the telematics unit to TVS's server |
| Screen mirroring | Wi-Fi clusters only, not iQube |

---

## 5. Research notes

### iQube read path

The iQube uses `u388.IncomingFrameIdentifier`, which only maps:
`0x06, 0x10, 0x11, 0x12, 0x13, 0x19, 0x23, 0x54, 0x6B, 0x6D, 0x9D, 0xF2`.
`0x19` is declared twice, so the U546 trip model wins. `0x11` is parsed and discarded.
`0x13 [5]` is annotated RESERVED and read by nothing (not charging). `0x10 [12]` is a
bitfield: bit 7 ignition, low bits call/voice-assist. `0x10 [11]` is read as both ride mode
and brightness in different paths. Trip B has a real offset conflict between the model
(`[8..9]`) and the receiver (`[9..10]`) - one capture with a known Trip B would settle it.

### iQube write path

Plaintext writes on `5352` with `WRITE_TYPE_DEFAULT`. Confirmed iQube-wired writes:
`5B 22` user id, `5B 4A` phone status, `5B 52` rider name, `5B 43` caller, `5B 53` SMS,
`5B 5C` location text, `5B 5D` climate text, `5A 4E`/`5B 4F` navigation, `5A 53/55` document
transfer, `5A F1` trip reset. Profile/caller images, mobile number, DOB, VIN, DND and call
state are not wired for iQube.

---

## 6. Evidence snapshots

- Cluster: `97%`, `DTE 102 km`, `ODO 18177.6 km` - matches dashq's decoded frames.
- Old app data: `VehicleCardInfo(... isOnline=false, syncStatus=Synced on 17 May 2025, soc=50.0, odometer=7920.3)`.
- Command test: `TX 9AF140...` then `write ... status=0`, no `0xF2` challenge, no vehicle action.
- Ride capture: `RX 5A100002C60E...` -> odo 18177.4; `RX 5A136103FC06...` -> 97%, 102 km.
