# Dogan — Project Description

Dogan is a Kotlin Android app for multi-mode vehicle monitoring and driving assistance (Watchman, Copilot, OFF). It captures camera frames on a duty cycle (open → still → close), detects vehicle jolts and cabin sound spikes, and uploads telemetry to a Dogan server.

## Tech stack

- Kotlin, Android 10–17 (`minSdk` 29, `targetSdk` 37, `compileSdk` 37)
- Android Gradle Plugin **9.1.1** + Gradle **9.3.1** (required for `compileSdk` 37; built-in Kotlin — no `kotlin-android` plugin)
- Jetpack Compose + Material 3 (Cursor Dark), CameraX, DataStore, OkHttp

## How to run

1. Build with Android Studio or `./gradlew :app:assembleDebug`.
2. Install on a physical Android 10+ device with a rear camera (USB debugging + ADB):
   - Windows: `.\install-on-phone-directly.ps1` (rebuilds from current sources by default; add `-Launch` to open the app, `-SkipBuild` to reuse an existing APK)
   - macOS/Linux: `./scripts/install-apk.sh --build --launch`
   - Or export only: `.\scripts\export-apk.ps1` / `./scripts/export-apk.sh`, then `adb install -r <apk>`
3. Open **Settings → Connectivity** (defaults: `dogan-api.xaigrok.ir:443`, `armin`/`dogan123`), Connect manually if needed, then arm a bay on the Dashboard.

## Main UI

Single-activity Compose Dashboard (no embedded preview): system-state panel, Watchman/Copilot bay cards (tap to arm, tap the active bay to return to Standby), recent activity, and Settings/Logs/Test tiles. Defaults: mode OFF, Connectivity disconnected (manual connect only). While monitoring, the camera stays powered only for each scheduled capture.

Settings tabs: Connectivity, Watchman, Copilot, General.

Alert sounds download from the server when connected. Watchman uses motion/sound sensors for bump and cabin-noise alerts.
