---
name: dashq verify
description: Build, test and verify dashq on the connected Android phone before handing work back
---

# dashq verify

Use this skill at the end of any code change in dashq.

## Required order

1. Run the unit tests.
2. Build.
3. For UI work, verify on the emulator (`emulator-5554`) and take a screenshot.
4. Install on the user's phone.
5. Launch and check for crashes.

Once a change is verified, always install it on the phone - the emulator is for checking, the phone is where the user runs it.

```powershell
. ..\..\env.ps1
.\gradlew.bat :phone:testDebugUnitTest
.\gradlew.bat :phone:assembleDebug
adb install -r phone\build\outputs\apk\debug\phone-debug.apk
adb shell am start -n dev.dashq.phone/.MainActivity
```

Never install a build whose tests fail.

## Device checks

```powershell
adb devices
adb logcat -d -v brief | Select-String 'FATAL EXCEPTION|AndroidRuntime'
adb shell pidof dev.dashq.phone
adb exec-out screencap -p > ..\..\work\logs\check.png
```

- A `FATAL EXCEPTION` may be from an unrelated app - always check the `Process:` line.
- Wireless ADB drops when the phone sleeps or leaves the network. Reconnect with
  `adb connect <mDNS name or ip:port>` instead of assuming the device is gone.

## Interaction etiquette

Do not send `adb shell input tap` while the user is using the phone - taps land in
whatever app is on screen and can disrupt their chat or typing. Either ask the user to
perform the steps, or confirm the dashq activity is the top resumed activity immediately
before each tap (`dumpsys activity activities | Select-String topResumedActivity`).

## What to verify per area

- BLE: connect, `Connected - waiting for data`, live speed/battery/odo, reconnect after
  ignition off/on.
- Cluster writes: only if the change touches them, and with the scooter nearby.
- UI: Dashboard, History, Settings tabs; Demo mode for animated values; debug log hidden
  unless enabled in Settings.
- History: a ride appears after a ride ends or on disconnect; Export/Import pickers open.
