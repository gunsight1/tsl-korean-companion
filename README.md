# TSL Korean Companion

Android companion app for the TSL electronic module, with Korean UI and BLE
discovery/connection support.

For this fork's Windows development setup and differences from the older
handoff notes, read [DEVELOPMENT.md](DEVELOPMENT.md). Run
`.\scripts\build.ps1` in PowerShell to configure the local environment, run
unit tests, and build the debug APK.

For cross-computer continuation, read [HANDOFF.md](HANDOFF.md) first. It records
the GitHub repository, build commands, S23/ADB checks, current BLE behavior,
and the remaining safety constraints.

## APK download

The latest debug APK is available at
[`artifacts/tsl-korean-companion-debug.apk`](artifacts/tsl-korean-companion-debug.apk).
Install it on a test device with `adb install -r`.

## Build

1. Open this folder in Android Studio.
2. Use JDK 17 and Android SDK 36 (or the installed compatible SDK).
3. Run `gradlew.bat :app:assembleDebug`.
4. Install `app/build/outputs/apk/debug/app-debug.apk` on the test phone.

The app requests Nearby devices and location permissions because Samsung
Android builds can suppress BLE advertisements without the runtime location
grant. The scan surface searches broadly, then displays only TSL/FFKJ devices
or advertisements carrying the FFF0 service. GATT connection is verified
against FFF0/FFF1 before receiving frames.

## Tests

```powershell
gradlew.bat :app:testDebugUnitTest
```

Generated build directories, local SDK paths, and investigation artifacts are
excluded from version control; source, layouts, resources, and design notes are
kept in the repository.
