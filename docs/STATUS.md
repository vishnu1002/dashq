# dashq - feature status

Last updated: 2026-12-19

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

- Live speed, battery, range, odometer, trip, mode, ignition.
- Link indicator: connected / ready / awake + last frame time.
- Raw frame log with auto-scroll, Clear log and Mark buttons.
- Persistent log file: `Android/data/dev.dashq.phone/files/logs/dashq-*.log`.

### Writes to the cluster

| Feature | Status | Notes |
| --- | --- | --- |
| Phone status heartbeat `5B 4A` every 5s | DONE | Required for the cluster to stream telemetry |
| Rider name `5B 52` | DONE | Shown briefly on the cluster welcome screen |
| Caller name `5B 43 02` / number `5B 43 01` | DONE | Repeated every 2s while ringing; stays until the call ends |

### Navigation (EXPERIMENTAL)

- Reads the Google Maps navigation notification and sends `5A 4E` control + `5B 4F` text every second.
- HUD stays on the cluster; instruction and ETA work.
- Distance only when Google Maps includes it in the instruction text; pictogram mapping unverified.

### Tests

19 unit tests: `IqubeFrameTest`, `NavigationPacketTest`, `NavTextTest`.
Run with `.\gradlew.bat :phone:testDebugUnitTest`.

---

## 2. Partially working

| Item | Problem |
| --- | --- |
| Turn-by-turn navigation | Distance often 0 (not in the notification), arrow mapping unverified |
| Lock / trunk bytes (`0x11` b11/b12) | Parsed but never consumed by TVS; never changed in our captures |
| Reconnect UX | Automatic, but no explicit Connect / Reconnect buttons |

---

## 3. Active implementation list

Ranked easy → medium. Excludes #18 (SMS sender), #23 (mobile number/DOB) and all
conditional items, per project decision on 2026-12-19. Numbers keep the original
research ids.

### Easy

| Rank | # | Feature | What it does | Depends on |
| --- | --- | --- | --- | --- |
| E1 | 13 | Cluster identity card | Show SKU, part revision, firmware, device name, old/new protocol | nothing |
| E2 | 11 | Overspeed alert | Notification when speed passes a configurable threshold | speed frame |
| E3 | 12 | Service reminder | "Service due in X km / Y days" from odometer + interval | odometer |
| E4 | 6 | Trip A/B display + reset detection | Show trip values, detect a reset | `0x19` |
| E5 | 2 | Correct metrics | Moving-time average speed, top speed, stopped time | ride state |
| E6 | 3 | 0-30 / 0-60 stopwatch | Clean acceleration timers with best-ever | speed frame |
| E7 | 4 | ECO/POWER split | Distance and time per mode, per-mode top speed | mode + odometer |
| E8 | 5 | Range / efficiency analytics | km per %, projected full range, DTE comparison | battery + odometer |
| E9 | 8 | Live ride snapshot | One model feeding UI, notification and widget | all frames |
| E10 | 9 | CSV/JSON export | Export rides and raw captures | ride records |
| E11 | 19 | Parking location text | Send the parked address to the cluster (`5B 5C`) | location permission |
| E12 | 21 | Custom text / destination reached | Short text lines to the cluster (`5B 4C`, `5B 63`) | cluster write |

### Medium

| Rank | # | Feature | What it does | Depends on |
| --- | --- | --- | --- | --- |
| M1 | 14 | Foreground BLE service | Keeps BLE, heartbeat and recording alive in the background | connection layer |
| M2 | 1 | Ride recorder + history | Per-ride record with all metrics | E5-E9 |
| M3 | 7 | Ignition-aware segmentation | Auto start/pause/resume/end, 15-minute rule | ride recorder |
| M4 | 10 | Lifetime stats | Totals, bests, per-month filters | ride history |
| M5 | 15 | Widget / Quick Settings tile | Battery and range at a glance | E9 |
| M6 | 16 | Local geofence alerts | Enter/exit alerts from phone GPS | location permission |
| M7 | 17 | Crash / fall detection | Impact detection, countdown, local notify or dialer | accelerometer |
| M8 | 20 | Climate/weather text | Short weather text to cluster (`5B 5D`) | weather source |
| M9 | 22 | Trip reset / select | Reset or switch Trip A/B from the app (`5A F1`) | cluster write, medium risk |

### Recommended build order

```
Phase 1 (quick wins):    E1 -> E2 -> E3 -> E4
Phase 2 (enabler):       M1 foreground service
Phase 3 (core recorder): E9 -> E5 -> E6 -> E7 -> E8 -> M2 -> M3 -> E10 -> M4
Phase 4 (extras):        M5 -> M6 -> M7 -> E11 -> E12 -> M8 -> M9
```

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
