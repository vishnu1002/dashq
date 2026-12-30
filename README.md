# dashq

A local-only dashboard for TVS vehicles, built around the BLE cluster link of a
TVS iQube. It talks directly to the scooter's cluster - no TVS account, no server,
and no internet permission.

The project has its own Git repository here (`app/dashq`), separate from the
workspace repository that holds the Morphe tooling.

## Requirements

- JDK 25 (LTS)
- Android SDK API 37 platform and build-tools 36.0.0+ (AGP may install its default build-tools)
- `adb` (only to install on a device)

On Windows, the workspace-root `env.ps1` sets up the JDK and SDK for the current shell. On Linux, export `ANDROID_HOME` and `JAVA_HOME` (see below).

## Build, test, install

Linux:

```bash
export JAVA_HOME="/usr/lib/jvm/java-25-openjdk-amd64"
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

chmod +x ./gradlew
./gradlew :phone:testDebugUnitTest
./gradlew :phone:assembleDebug
adb install -r phone/build/outputs/apk/debug/phone-debug.apk
```

Windows (PowerShell):

```powershell
cd D:\Workspace\DEV\morphe
. .\env.ps1

cd app\dashq
.\gradlew.bat :phone:testDebugUnitTest
.\gradlew.bat :phone:assembleDebug
adb install -r phone\build\outputs\apk\debug\phone-debug.apk
```

Run the tests before installing - the AGENTS instructions require it.

For a release build (R8 + resource shrinking):

```powershell
.\gradlew.bat :phone:assembleRelease
# phone\build\outputs\apk\release\phone-release.apk   (~1.4 MB)
```

Release signing reads `DASHQ_RELEASE_STORE_FILE`, `DASHQ_RELEASE_STORE_PASSWORD`, `DASHQ_RELEASE_KEY_ALIAS` and `DASHQ_RELEASE_KEY_PASSWORD` from Gradle properties (normally `~/.gradle/gradle.properties`, never committed). Without them the build produces an unsigned `phone-release-unsigned.apk`, which you can sign manually with `apksigner sign ...`. R8 is enabled, so smoke-test a signed release on the phone after changing dependencies or reflection-heavy code.

Once a change is verified (tests, plus the emulator for UI), install the debug APK on your phone.

## Checks

```powershell
.\gradlew.bat spotlessApply        # format Kotlin/Java/misc files
.\gradlew.bat spotlessCheck :phone:lintDebug :phone:testDebugUnitTest
```

- **Spotless** with ktlint and google-java-format; it ratchets to files changed since `origin/main`, so it stays fast.
- **Android Lint** with `phone/lint-baseline.xml` for pre-existing issues.
- **Unit tests** (JVM unit tests + Robolectric Compose UI tests).
- CI runs the same three checks from `.github/workflows/checks.yml`.

Gradle caching, parallel builds and the configuration cache are enabled in `gradle.properties`.

## Layout

```
app/dashq/
├── phone/                     Android app module (Kotlin + Compose + Java)
│   └── src/main/
│       ├── java/dev/dashq/phone/
│       │   ├── BleController.java            GATT link, reconnect, heartbeat, ride recording
│       │   ├── DashService.java              foreground service that owns the link
│       │   ├── DashTileService.java          Quick Settings connect/disconnect tile
│       │   ├── DashNotificationListener.java caller + navigation forwarding
│       │   ├── MainActivity.java             UI and permissions
│       │   └── BleLink.java                  notification listener -> BLE writer bridge
│       └── kotlin/dev/dashq/phone/
│           ├── core/                        pure logic (no Android imports)
│           ├── data/                        ride record + history storage
│           └── ui/                          Compose screens, theme, state bridge, haptics
├── capture/                   BLE capture notes and frame decoder
├── docs/                      STATUS.md, MIGRATION_PLAN.md, CODE_REVIEW.md
└── .opencode/skills/          reusable project skills for OpenCode agents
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

## Docs

- `docs/STATUS.md` - what works, what is planned, what cannot work
- `docs/MIGRATION_PLAN.md` - Java to Kotlin/Compose migration and task tracker
- `docs/REDESIGN_PLAN.md` - full-screen TFT UI redesign spec and task tracker
- `docs/CODE_REVIEW.md` - known bugs and improvements
- `docs/reference-links.md` - Android/Compose documentation links for the UI work
- `docs/android-skills.md` - installed Android agent skills and their source
- `docs/testing.md` - test strategy, commands and coverage
- `docs/emulator.md` - headless emulator setup for UI work and screenshots
- `docs/performance.md` - Compose performance audit and follow-ups
- `docs/PONYTAIL_AUDIT.md` - ponytail whole-repo audit findings and fix-tracking backlog
- `AGENTS.md` - instructions for coding agents working in this repo
