## Learned User Preferences

- Use the `dogan` name and `/api/v1/` API path prefix
- Prefer a dedicated Settings screen for endpoints and mode options rather than inline configuration on the main screen
- Do not commit git changes unless explicitly asked

## Learned Workspace Facts

- Dogan is a Kotlin Android app for multi-mode vehicle monitoring (Watchman, Copilot, OFF)
- Targets Android 10 through Android 17 (`minSdk` 29, `targetSdk` 37, `compileSdk` 37); rear camera required, front camera and microphone optional
- Main screen is a Compose Dashboard (no live preview): system-state panel, Watchman/Copilot bay cards (tap to arm, re-tap active bay → Standby), recent activity and Settings/Logs/Test tiles
- Preview opens from section settings only when a mode is already active (CameraActivity); Watchman preview shows jolt/sound HUD; Exit kills the process
- Connect/Disconnect lives in Connectivity settings (manual only; default Disconnected; no auto-connect); API URL is a combined host:port field
- Settings are section tabs (Connectivity, Watchman, Copilot, General); each change auto-saves to DataStore and `PUT /api/v1/settings` when connected
- Defaults: operating mode OFF; no interval settings — the phone sends telemetry/images only when the server asks via pending actions (`capture` = image+telemetry, `telemetry` = data only); recording off when present; sound monitoring on; motion sampling High; ambient light on; Watchman GPS Balanced; Copilot GPS High + hold wake lock
- Capture camera is duty-cycled (open → still → close); Watchman skips camera when On demand and no pending capture, uses settings GPS accuracy (default balanced), timed wake locks; battery knobs in General/Watchman/Copilot Settings
- Frame quality UI: LOW / BALANCED / HIGH / ORIGINAL; FPS adjusted with +/- steppers
- Watchman/Recording link to History, Logs, Preview when those screens exist
- HTTP API prefix is `{base}/api/v1/`; auth is username/password via `POST /auth` (defaults `armin`/`dogan123` in `credentials.txt`)
- Camera frames upload only to Dogan API telemetry (`POST /api/v1/telemetry`); never call OpenCode or put `OPENCODE_GO_*` / `oc_sk_*` in the Android app — the API forwards to OpenCode Go server-side
- Default Connectivity host: API `dogan-api.xaigrok.ir:443`
- Telemetry includes `ambient_light_lux`, `cpu_usage_percent`, `ram_usage_percent`
- SSL cert issues log warnings and use permissive trust for self-hosted servers
- Local Docker: API **8090**; Android `http://<host-ip>:8090/dogan`
- Android UI is Jetpack Compose under `app/src/main/java/com/dogan/ui/` (Cursor Dark tokens in `ui/theme/Theme.kt`); the app has no live-video publisher or stream settings
- While connected, each server-ask poll cycle first syncs settings once (`ServerSettingsSync.syncOnce` → `GET /api/v1/settings`, reusing the service's pooled HTTP client), then long-polls `GET /api/v1/actions/pending?wait_sec=20`; backlog/diagnostic uploads run only on idle cycles (poll returned no asks) so they never delay answering the next ask. Dual-camera (`both`) stills are captured sequentially (rear, then front) because CameraX binds one use-case set at a time
- `CaptureService` runs when mode ≠ OFF; Watchman uses motion/sound alerts (no on-device OD AI)
- Section Logs filter by mode/area; main Logs shows all
- APK export: `scripts/export-apk.ps1` / `scripts/export-apk.sh`
- APK USB/ADB install: `install-on-phone-directly.ps1` (root; rebuilds by default; `-SkipBuild` / `-Launch` optional) / `scripts/install-apk.sh`
