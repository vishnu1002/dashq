# dashq - feature status

Last updated: 2026-12-19

Legend: **DONE** = implemented and seen working on the iQube · **EXPERIMENTAL** =
implemented but unverified or partially working · **TODO** = planned · **NO** =
not possible with what we know.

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
| `0x19` | Trip A / Trip B distance | DONE |
| `0x6D` | SKU id, BLE part revision | DONE |
| `0x7D` | Cluster / device name (`TVSiQUBE...`) | DONE |
| `0x11` | b4, DND, call mute, lock byte, trunk byte, call state | DONE (raw; lock/trunk meaning unconfirmed) |
| checksum | `255 - sum(bytes[0..17]) % 256` | Parsed and flagged; real cluster frames often fail it, so it is informational |

### UI

- Live speed, battery, range, odometer, trip, mode, ignition.
- Link indicator: connected / ready / awake + last frame time.
- Raw frame log with auto-scroll and a Clear log button.
- Mark button to annotate captures.
- Persistent log file: `Android/data/dev.dashq.phone/files/logs/dashq-*.log`.

### Writes to the cluster

| Feature | Status | Notes |
| --- | --- | --- |
| Phone status heartbeat `5B 4A` every 5s | DONE | Required for the cluster to stream telemetry |
| Rider name `5B 52` | DONE | Shown briefly on the cluster welcome screen |
| Caller name `5B 43 02` / number `5B 43 01` | DONE | Repeated every 2s while ringing; stays until the call ends |

### Navigation (EXPERIMENTAL)

- Reads the Google Maps navigation notification (`category=navigation`).
- Sends `5A 4E` control + `5B 4F` instruction text every second.
- Instruction and ETA work; the HUD stays on the cluster.
- Distance is only available when Google Maps includes it in the instruction
  text (`"120 m · Turn right ..."`); on `"Head toward ..."` it is `0`.
- ETA is derived from the arrival clock time (`"Arrive 3:50 pm"`).
- Pictogram ids are a best-effort mapping and have not been verified.

### Tests

- `IqubeFrameTest` - real captured frames.
- `NavigationPacketTest` - packet layout.
- `NavTextTest` - real Google Maps strings, distance, ETA, instruction, pictogram.

Run with `.\gradlew.bat :phone:testDebugUnitTest`.

---

## 2. Partially working / needs more work

| Item | Problem |
| --- | --- |
| Turn-by-turn navigation | Works, but distance is often 0 and the arrow mapping is unverified |
| Lock / trunk bytes (`0x11` b11/b12) | Never changed across many states; semantics unconfirmed |
| Charging indication | No confirmed charging bit; the inferred indicator was removed |
| Reconnect UX | Works automatically, but there are no explicit Connect / Reconnect buttons or state history |

---

## 3. Planned / future implementation list

1. **Ride capture and decoding** - mark the start/end of a ride, decode the
   remaining `0x10` / `0x11` / `0x19` bytes (mode changes, speed, trip) from a
   real ride.
2. **Ride recording and history** - distance, duration, average/top speed,
   ECO/POWER split, saved locally with CSV/JSON export.
3. **Foreground service** - keep the BLE link and auto-connect alive when the
   app is in the background.
4. **Service reminder** - local computation from odometer + date, shown as a
   card and notification (the iQube cluster has no service field we can write).
5. **Profile picture / wallpaper transfer** - `0x54` document transfer.
   Risky (a bad transfer can leave a broken image or a stuck doc screen), so
   it must be staged: offline frame validation, profile picture first,
   wallpaper (iQube slot 6) last.
6. **DND forwarding** - possible, but deliberately not wanted right now.
7. **Widget / Quick Settings tile** - battery and range at a glance.
8. **Multi-vehicle support** - other TVS models use different service UUIDs
   and frame parsers.
9. **Charging / battery analytics** - only if a reliable signal is found.

---

## 4. Won't work (based on tests or code)

| Feature | Why |
| --- | --- |
| Lock / unlock / trunk / find-me commands | Written to the cluster successfully, but the iQube never acted or challenged (tested find-me, unlock, trunk) |
| Music display on the iQube cluster | The iQube BLE sender has no music path; only U467 implements it |
| Cluster theme / dark mode from the phone | No command exists; `clusterTheme` only travels with weather/traffic data |
| Full theme change via wallpaper | Wallpaper is one image slot; it does not change layout/colors |
| Live tracking, ride history, subscription status | Server-side data, not available over the cluster link |
| Paid/subscription feature unlock | Requires server authorization |
| Reading the vehicle's GPS from the cluster | Location comes from the telematics unit to TVS's server |

---

## 5. Evidence snapshots

- Cluster: `97%`, `DTE 102 km`, `ODO 18177.6 km` (matches dashq's decoded frames).
- Old app data: `VehicleCardInfo(... isOnline=false, syncStatus=Synced on 17 May 2025, soc=50.0, odometer=7920.3)` -
  the TVS server record was stale; dashq reads the cluster directly.
- Command test: `TX 9AF140...` then `write ... status=0`, no `0xF2` challenge,
  no vehicle action.
