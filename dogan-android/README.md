# Dogan (Android 10–17)

Multi-mode Kotlin Android app for vehicle monitoring and driving assistance, built with Jetpack Compose and the Cursor Dark design system shared with the Dogan web console. Supports Watchman and Copilot modes with motion/sound alerts and telemetry upload to a configurable **Dogan** HTTP server.

## Overview

| | |
|---|---|
| **Purpose** | Parked-vehicle security and driving copilot assistance |
| **Platform** | Android 10–17 (Kotlin, API 29–37), rear camera required |
| **UI** | Jetpack Compose, Material 3, single activity |
| **Backend** | Dogan REST API on a server you configure |

## Modes

- **Watchman** — Detects jolts, people near car, sharp sounds
- **Copilot** — Driving assistance: intrusion warnings, speed limits, speed cameras

## How to use

1. Install and open the app. Grant Camera, Microphone, and Location permissions.
2. Open **Settings → Connectivity**, enter the server host/port and username/password, then **Connect**.
3. On the **Dashboard**, tap the **Watchman** or **Copilot** bay to arm it; tap the active bay to return to Standby.
4. Use the Settings tabs (Connectivity, Watchman, Copilot, General) to tune detection and intervals. Changes auto-save and push to the server when connected.
5. Use **Diagnostics** to test internet reachability and server API health/authentication.

The app uploads telemetry and camera stills to the API. It does not publish a live stream.

## Telemetry

The app uploads a fixed telemetry payload on its interval (default 5s) via `POST /api/v1/telemetry`. See [Dogan Server API](Docs/dogan-server-api.md).

## Build

Open in Android Studio (Giraffe+), sync Gradle, run on a physical device with rear camera. From a shell:

```bash
cd dogan-android
JAVA_HOME="C:/Program Files/Java/jdk-23" \
ANDROID_HOME="C:/Users/armin/AppData/Local/Android/Sdk" \
./gradlew :app:assembleDebug
```

Server base URL must include `/dogan` (e.g. `http://192.168.1.10:8090/dogan`). Docker compose publishes the API on host port **8090**.

## Permissions

Camera, Microphone, Location, Internet, Notifications, Foreground Service (camera/microphone/location).
