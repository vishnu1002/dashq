# Emulator

Last updated: 2026-12-20

A headless Android emulator for UI work, screenshots and instrumented tests.
It is **not** a substitute for the scooter: it has no real BLE, no iQube cluster
and no bond, so BLE and cluster writes are still verified on the phone.

## Installed

| Item | Value |
| --- | --- |
| SDK | `D:\Workspace\DEV\morphe\.tools\android-sdk` (via `env.ps1`) |
| Emulator | `$ANDROID_HOME\emulator\emulator.exe` |
| System image | `system-images;android-35;google_apis;x86_64` |
| AVD | `dashq` (`C:\Users\GHOST\.android\avd\dashq.avd`, Pixel 6) |
| Acceleration | WHPX - `emulator -accel-check` reports "installed and usable" |
| adb serial | `emulator-5554` |

## Start

The emulator directory is not on `PATH`; call it by full path. Run it in the
background (headless):

```powershell
. ..\..\env.ps1
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd dashq -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect
```

Wait for boot before using it:

```powershell
$deadline = (Get-Date).AddMinutes(4)
do {
    $boot = adb -s emulator-5554 shell getprop sys.boot_completed 2>$null
    if ($boot -eq '1') { break }
    Start-Sleep -Seconds 3
} while ((Get-Date) -lt $deadline)
```

## Install, launch, screenshot

```powershell
adb -s emulator-5554 install -r phone\build\outputs\apk\debug\phone-debug.apk
adb -s emulator-5554 shell am start -n dev.dashq.phone/.MainActivity
adb -s emulator-5554 exec-out screencap -p > screenshot.png
```

## Instrumented tests

Once `androidTest` dependencies exist:

```powershell
.\gradlew.bat :phone:connectedDebugAndroidTest
```

## Stop

```powershell
adb -s emulator-5554 emu kill
```

## Notes

- The phone and the emulator can be connected at the same time - always pass
  `-s <serial>` to adb.
- First boot is slower (a minute or two); later boots are faster.
- Test different screens with `adb -s emulator-5554 shell wm size 400x900` /
  `wm density`, or by creating additional AVDs.
- Robolectric UI tests still run on the JVM without the emulator; use the
  emulator when you need real rendering, screenshots or instrumented tests.
