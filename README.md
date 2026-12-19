# dashq

A local-only dashboard for TVS vehicles, built around the BLE cluster link of a
TVS iQube. It talks directly to the scooter's cluster - no TVS account, no server,
and no internet permission.

## Build and run

Requirements: JDK 21, Android SDK (platform 36, build-tools 36).

```powershell
cd D:\Workspace\DEV\morphe
. .\env.ps1

cd app\dashq
.\gradlew.bat :phone:testDebugUnitTest :phone:assembleDebug
adb install -r phone\build\outputs\apk\debug\phone-debug.apk
```

## Layout

```
app/dashq/
├── phone/                     Android app module (Java, no AndroidX)
│   └── src/main/java/dev/dashq/phone/
│       ├── MainActivity.java        BLE link, UI, status packet, rider name
│       ├── DashNotificationListener.java  caller + navigation forwarding
│       ├── IqubeFrame.java         cluster frame decoder
│       ├── NavigationPacket.java   cluster navigation packets
│       ├── NavText.java            Google Maps text parsing
│       └── BleLink.java            bridge from the listener to the BLE writer
├── capture/                   BLE capture notes and frame decoder
└── docs/STATUS.md             what works, what is planned, what cannot work
```

## BLE protocol (iQube)

| Item | Value |
| --- | --- |
| Service | `5456534D-5647-5341-5342-454E544F5251` |
| Read / notify | `00005354-0000-1000-8000-00805f9b34fb` |
| Write | `00005352-0000-1000-8000-00805f9b34fb` |
| CCC | `00002902-0000-1000-8000-00805f9b34fb` |

Frames are 20 bytes: start (`5A`), data id, 16-byte payload, checksum, `FF`.
The cluster only streams telemetry while the phone sends its periodic `5B 4A`
status packet.
