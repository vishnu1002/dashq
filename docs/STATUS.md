# dashq - feature status

Last updated: 2026-12-19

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

## 3. Research-backed feature backlog

Ranked by value vs risk. "Evidence" refers to the audit of the TVS app.

### Tier 1 - safe, high value (all from cluster data)

| # | Feature | Data | Effort |
| --- | --- | --- | --- |
| 1 | Ride recorder + history (start/end, distance, duration, moving time, top/avg speed, battery start/end, DTE, trip A/B, ECO/POWER, 0-30/0-60, CO2) | `0x10`, `0x13`, `0x19` | Medium |
| 2 | Correct metrics: moving-time average speed, top speed, stopped time (TVS uses a naive sample mean) | `0x10` | Easy |
| 3 | Clean 0-30 / 0-60 stopwatch with best-ever (TVS's implementation has timing bugs) | `0x10` | Easy |
| 4 | ECO / POWER distance + time split, per-mode top speed | `0x10` | Easy |
| 5 | Range / efficiency analytics: km per %, projected full-charge range, DTE vs computed | `0x10`, `0x13` | Easy |
| 6 | Trip A/B tracking + reset detection | `0x19` | Easy |
| 7 | Ignition-aware ride segmentation: auto start, 15-minute pause/resume, auto end | `0x10 [12]` | Medium |
| 8 | Live ride snapshot stream for UI/notification | all | Easy |
| 9 | CSV/JSON export + replay of captured frames | local | Easy/Medium |
| 10 | Lifetime stats + period filters | local | Medium |
| 11 | Overspeed alert (threshold + notification) | `0x10` | Easy |
| 12 | Local service reminder (odometer/date interval) | `0x10` + settings | Easy |
| 13 | Cluster identity card (SKU, part revision, firmware, name, old/new protocol) | `0x6D`, `0x9D`, `0x7D` | Easy |
| 14 | Foreground BLE service (keeps the link and recording alive) | connection | Medium (enabler) |
| 15 | Widget / Quick Settings tile | last frames | Medium |
| 16 | Local geofence alerts (opt-in location permission) | phone GPS | Medium |
| 17 | Crash/fall detection with local notification or dialer (no server) | accelerometer + `0x10` | Medium |

### Tier 2 - cluster writes, low to medium risk

| # | Feature | Packet | Effort / risk |
| --- | --- | --- | --- |
| 18 | SMS sender on cluster | `5B 53` | Easy / low |
| 19 | Parking location text | `5B 5C` | Easy / low (location permission) |
| 20 | Climate / weather text | `5B 5D` | Easy-medium / low |
| 21 | Custom text line 1/2 and destination-reached text | `5B 4C`, `5B 63`, `5B 4C 00 00` | Easy-medium / low |
| 22 | Trip reset / trip select | `5A F1` | Medium / medium (changes your trip data) |
| 23 | Mobile number / DOB (not wired for iQube, unknown effect) | `5B 81`, `5B 80` | Easy to send / unknown |

### Tier 3 - risky or uncertain

| # | Feature | Packet / channel | Effort / risk |
| --- | --- | --- | --- |
| 24 | Digital docs transfer (slots 1,2,3,17,18) | `5A 53` / `5A 55` | Medium-hard / high |
| 25 | Wallpaper (slot 6) | `5A 53` / `5A 55` | Medium-hard / high |
| 26 | Follow-me headlamp timer | `5B 73` id 18 | Medium-hard / medium-high |
| 27 | Idle start-stop timer | `5B 73` id 9 | Medium-hard / high |
| 28 | Music metadata/state (packets accepted, display not) | `5B 60-65` | Medium / low payoff |
| 29 | TSL / indicators | `5A F1` | Hard / high |
| 30 | Wear OS companion | Wear Data Layer | Hard |
| 31 | HUD output | proprietary SDK | Hard |

### Explicitly not worth doing

- **Vehicle mode** - `sendVehicleMode` is a no-op in the iQube/Ntorq provider.
- **News / cricket / football** - internet-dependent.
- **Social-media notifications** - `5B 9C`, possible but low value.
- **DND / mute forwarding** - only the U388 path sends it.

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
