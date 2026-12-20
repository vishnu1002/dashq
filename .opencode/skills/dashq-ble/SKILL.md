---
name: dashq BLE link
description: Work on the TVS iQube BLE connection, frame parsing, cluster writes and log captures in dashq
---

# dashq BLE link

Use this skill when touching the Bluetooth link, the frame parser, packets written to
the cluster, or when debugging connection problems.

## GATT facts (iQube)

| Item | Value |
| --- | --- |
| Service | `5456534D-5647-5341-5342-454E544F5251` |
| Read / notify | `00005354-0000-1000-8000-00805f9b34fb` |
| Write | `00005352-0000-1000-8000-00805f9b34fb` |
| CCC | `00002902-0000-1000-8000-00805f9b34fb` |

The scooter is usually already bonded (`TVSiQUBE...`). Connect with auto-connect when it
does not advertise, and re-enable notifications on every reconnect.

## Frame format

20 bytes: `[0]` start (`5A`, `9B` accepted), `[1]` data id, `[2..17]` payload,
`[18]` checksum, `[19]` `FF`.

Checksum is `255 - (sum(bytes[0..17]) % 256)`. **Never reject a frame for a bad
checksum** - real iQube frames often fail it and the TVS app keeps processing them.

## The heartbeat is mandatory

The cluster only streams telemetry while the phone sends `5B 4A` (phone status) every
~5 seconds. If frames stop after connecting, the heartbeat is the first thing to check.

## Writing to the cluster

- Every write goes through `BleController.writeToScooter` -> the serialized queue.
  One GATT operation may be in flight at a time; a second write returns false and is lost.
- Confirmed to render: rider name (`5B 52`), caller info (`5B 43` + text), navigation
  (`5A 4E` control + `5B 4F` text). The cluster shows each briefly; repeats keep it alive.
- Do not attempt: lock/unlock/trunk/find-me (iQube ignores them), music (no iQube display
  path), profile picture (explicitly disabled for iQube), cluster theme.

## Debugging

```powershell
adb logcat -s DashqBle:V
```

- App log tag: `DashqBle`. Frames print as `RX <hex>`; writes as `TX <hex>  (label)`.
- Persisted logs: `Android/data/dev.dashq.phone/files/logs/dashq-*.log` on the phone.
- Decode captures offline with `capture/decode-frames.ps1 <file>`.
- Without the scooter, use the in-app Demo mode (Settings -> Demo) to exercise the UI.

## Confirmed vs unconfirmed

Confirmed: speed, odometer, battery %, range (DTE), trip A/B, ride mode, ignition bit,
device name, SKU, firmware version.

Unconfirmed: `0x11` bytes 11/12 (TVS labels them lock/trunk, they never changed on the
iQube), `0x13` byte 5 (reserved, not charging), exact ignition semantics (`0x10 [12]`
is a bitfield), Trip B offset (model says `[8..9]`, receiver says `[9..10]`).

## File map

- `phone/src/main/java/dev/dashq/phone/BleController.java` - link, reconnect, heartbeat, queue
- `phone/src/main/java/dev/dashq/phone/DashService.java` - foreground owner
- `phone/src/main/java/dev/dashq/phone/DashNotificationListener.java` - caller/nav forwarding
- `phone/src/main/kotlin/dev/dashq/phone/core/IqubeFrame.kt` - frame decoder
- `phone/src/main/kotlin/dev/dashq/phone/core/NavigationPacket.kt` - nav packets
