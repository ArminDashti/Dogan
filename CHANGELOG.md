# Changelog

## WebUI 1.2.1 / Android 4.1.1

### Fixed
- **Capture now could take very long to appear on the Device page:** the 5s
  poll re-downloaded the thumbnail and full image on every tick and discarded
  any fetch still running when the next tick started, so a slow download
  could starve the new frame indefinitely. Polls now check metadata only
  (`GET /devices/:id/last-image`), download blobs once per new frame id, and
  skip ticks while a fetch is in flight. After **Capture now** the page polls
  metadata every second until a new frame id arrives (60s), keeping the
  button in a waiting state meanwhile. On the phone, backlog/diagnostic
  uploads now run only on idle poll cycles (never between answering asks),
  settings sync reuses the service's pooled HTTP client instead of a fresh
  TLS connection per cycle, and `both`-camera stills are captured
  sequentially instead of racing two CameraX binds.
  WebUI `1.2.1`; Android `4.1.1` (versionCode 22); API unchanged.

## API 3.3.1

### Changed
- **`dogan-cv` is standalone:** the container is now stateless — it takes an
  image + a prompt on `POST /analyze` and returns the vision model's analysis.
  It no longer stores frames (`POST /frames` and the `path` mode are gone) and
  needs no shared volume; it ships its own `docker-compose.yml`. The API
  persists camera frames itself and only calls `dogan-cv` for analysis, so
  the external API (`/frame`, `/telemetry`, `/vision/*`) is unchanged.
  API `3.3.1`; WebUI and Android unchanged.

## API 3.3.0

### Added
- **Object detection in vision analysis:** `POST /vision/analyze` and
  `GET /vision/latest` now return `detections` — objects the vision model
  found in the frame, each `{label, confidence, box}` with box coordinates
  normalized to 0–1000 of image width/height. The default CV prompt asks the
  model for people/vehicles as JSON; plain-text replies still work and return
  an empty list. Detections are stored with the analysis record.
  API `3.3.0`; WebUI and Android unchanged.

## WebUI 1.2.0

### Added
- **Gallery multi-select delete:** tick the corner checkbox on any captures
  (selection survives paging) and choose "Delete selected (n)" in the header.
  Selected images are deleted one by one via `DELETE /images/:id`; a partial
  failure keeps the failed ids selected and reports how many were deleted.
  WebUI `1.2.0`; API and Android unchanged.

## WebUI 1.1.1

### Fixed
- **Capture now never reached the phone:** The production WebUI image was built
  without an API base URL, so `app-config.json` was empty and the bundle fell
  back to `http://localhost:8080/dogan/api/v1` — the visitor's own machine. On
  a PC with the local Docker stack running, the console silently talked to the
  local (stale) API, so Capture-now asks landed in the local DB for an offline
  device while the phone polls production. The fallback now derives
  `dogan-api.*` from `dogan.*` hosts and only uses localhost on local hosts;
  T3 images are built with `DOGAN_API_BASE_URL`/`VITE_API_BASE_URL` set. The
  Device page capture message also shows the request time instead of the
  previous frame's timestamp. WebUI `1.1.1`; API and Android unchanged.

## 4.1.0 / API 3.2.0 / WebUI 1.1.0

### Changed
- **Server-driven sends (architecture):** The phone no longer sends telemetry or
  images on Android-side intervals. All interval settings are removed from the
  Android app (telemetry/upload/settings-sync/screen-on and per-sensor fields,
  DataStore keys, server sync, and the Settings "Intervals" section), and the
  dead interval plumbing is removed from the WebUI Settings page and the API
  web-settings payload. Instead `CaptureService` long-polls
  `GET /api/v1/actions/pending?wait_sec=20`: a `capture` ask sends
  image+telemetry, a `telemetry` ask sends data only, and asks are acked only
  after a successful upload. Android `4.1.0` (versionCode 21); API `3.2.0`;
  WebUI `1.1.0`. Supersedes the 4.0.4 upload-wake design.

### Added
- **Gallery delete / flush:** `DELETE /images/:id` removes one capture (row,
  JPEG, and generated thumbnail); `DELETE /images` flushes the whole gallery
  at once and returns `{"deleted": n}`. The WebUI Gallery page gains a
  "Flush all" button in the header and a Delete action in the image lightbox,
  both confirmed before anything is removed. API `3.2.0`; WebUI `1.1.0`;
  Android unchanged.

## 1.0.2

### Fixed
- **Metrics blank when the Settings default device has no readings:** Prod's
  `default_device_id` pointed at a diag/test device (`pc-diag`) that never sent
  telemetry, so the Metrics page — which has no device picker — only showed
  "no metrics found for device" even though the real phone had data. The page
  now falls back to the most recently active device that has metrics and makes
  it the selected device (healing the saved default). WebUI `1.0.2`; API and
  Android unchanged.

## 4.0.4

### Fixed
- **Android inline-frame upload:** Telemetry rows carrying camera frames no longer
  wait for the next upload-interval tick. Enqueueing a row (or reconnecting the
  server) now wakes the upload loop immediately, the uploader drains the whole
  queued backlog in one pass instead of 10 rows per interval, and a failed batch
  backs off 5s instead of retrying every queued row. Frames queued behind a
  disconnection flush as soon as the connection is back. Android `4.0.4`
  (versionCode 20); API and WebUI unchanged.

## 5.0.1

### Fixed
- **Gallery broken images:** Some captures (e.g. ids 842–846 on prod) were
  stored as zero-filled files: rear/front frames of one telemetry post share a
  captured-at timestamp, and frame filenames only had second precision, so
  same-second writes overwrote one file — and no JPEG validation meant a
  garbage write was kept, listed in the gallery, and served as `image/jpeg`.
  The API and dogan-cv now reject non-JPEG payloads at ingest, filenames are
  unique per write, `GET /images` skips already-corrupt stored files, and the
  WebUI rejects non-image blob responses instead of rendering broken tiles.
  API `3.1.1`, WebUI `1.0.1`; Android unchanged.

## 4.0.3

### Fixed
- **Android telemetry upload:** Force HTTP/1.1 in `DoganApiClient` (h2 stream resets
  were dropping large telemetry POSTs), cut connect/read/write timeouts to 15s/30s/30s,
  retry a failed POST once on a fresh connection after a transport error, and raise the
  `CaptureService` watchdog grace from 30s to 90s so slow uploads no longer spawn
  duplicate telemetry loops. Upload-failure logs now report the real body size.
  Android `4.0.3` (versionCode 19); API and WebUI unchanged.

## 5.0.0

### Removed (breaking)
- **Streaming everywhere:** Deleted the MediaMTX and coturn containers and their
  T3 overlay, `mediamtx.yml`, TURN verification/patch scripts, all `/streaming`,
  `/webrtc`, `/mediamtx`, and `/devices/:id/stream` API handlers, the
  `internal/mediamtx` and `internal/streaming` packages, the `webrtc_connections`
  table and WebRTC store methods, and the related config/env fields.
- **WebUI:** Removed the Stream page, WHEP/HLS players, camera panel, WebRTC
  session log, stream health fields, and the `hls.js` dependency. Device now
  shows the latest capture with a **Capture now** action instead of a live feed.
- **Docs:** Updated API, WebUI, and Android docs to describe capture/telemetry
  only; removed the MediaMTX/TURN subdomain guide.
- API `5.0.0`, WebUI `1.0.0`.

## 4.0.2

### Fixed
- **Local Docker:** `dogan rebuild` now builds each stack from its own project
  directory before recreating containers. Previously a single combined
  `compose up --build` resolved the WebUI's `build.context: .` against the API
  directory, so `dogan-webui:latest` was built from the API source and the
  WebUI container ran the Go server instead of nginx.

## 4.0.1

### Changed
- **Android docs:** Removed the remaining phone-side streaming references from `README.md`, `PRODUCT.md`, `DESIGN.md`, `AGENTS.md` and `Docs/`. App-behavior docs now describe the Compose Dashboard, Settings tabs and API-only Diagnostics; server WHIP/WHEP endpoints are marked as web/other-publisher only.
- Android `4.0.1` (versionCode 18); API and WebUI unchanged.

## 4.0.0

### Changed (breaking)
- **Android:** Rebuilt the app from scratch on **Jetpack Compose** with a single-activity, state-driven navigation model (Dashboard → Settings / Logs / Diagnostics), replacing the four View-based activities and every XML layout.
- **Android:** Adopted the **Cursor Dark** design system shared with the web console — near-black surfaces, Nord-blue primary, amber live signal, Bricolage Grotesque + IBM Plex Mono — with a status-first Dashboard (mode bays, link/ping/mode readout, recent activity).
- **Android:** Settings is now section tabs (Connectivity, Watchman, Copilot, General) with Compose switches, dropdowns and debounced auto-saving fields; Logs gains section filters and Diagnostics covers internet and API checks.
- **Android:** Removed the WebRTC/WHIP/WebSocket publisher, MediaMTX/TURN session plumbing, stream settings, stream status and the RootEncoder dependency. The phone no longer publishes a live stream; API telemetry and frame upload are unchanged.
- Android `4.0.0` (versionCode 17); API and WebUI unchanged.

### Fixed
- **Android:** Restored compilation on `main` — `AudioCapture` now receives a context and owns the `RECORD_AUDIO` permission check used by `CaptureService`.

## 3.2.0

### Changed
- **WebUI:** Rebuilt the console around a new **Field Console** design system: graphite-green instrument surfaces, signal-lime interactivity, amber live attention, hazard-stripe accents, Barlow + IBM Plex Mono, numbered navigation channels and a technical grid background.
- **WebUI:** Device is now an operations cockpit — selectable device strip, live feed, telemetry readout, last capture and session events in one view.
- **WebUI:** Stream gets an immersive feed and a dedicated control dock (transport segmented control, start/stop/capture, live readout); Gallery uses hover-captioned tiles and a keyboard-dismissable lightbox; Metrics adds a current-readings strip and reworked chart cards; Logs, Settings and Profile share the same panel system.
- **WebUI:** Responsive shell with an off-canvas navigation drawer below 900px; API health, stream readiness and TURN domain are surfaced in the rail.
- WebUI `0.6.0`; API and Android unchanged.

## 3.1.0

### Added
- **WebUI:** One Metrics page with seven charts (battery, battery temperature, noise, jolt, SIM 1 signal, SIM 2 signal, server–phone latency), each drawing today and yesterday on the same hour axis. Signal charts colour segments by 2G/3G/4G/5G.
- **API:** `range=today_yesterday` with `bucket` averaging (15-minute default) for chart history, Tehran-local day boundaries, and `sim1_signal_dbm` / `sim2_signal_dbm` telemetry fields. SIM 2 is stored for when the phone starts reporting it.
- **WebUI:** Stream page gets its own Streaming panel with Play, Stop and the HLS/WebRTC protocol choice.

### Changed
- **WebUI:** Device is chosen once in Settings and reused by Device, Stream and Metrics; the per-section device dropdowns are gone. Sidebar is Device, Stream, Gallery, Logs, Metrics, Settings.
- **WebUI:** Settings regrouped into Device, Display, Alerts and grouped sensor intervals, with a sticky Save bar.
- **Gallery:** shows and keeps only today's captures; older photos are deleted with the other retention data.
- API `3.1.0`, WebUI `0.5.0`.

## 3.0.2

### Fixed
- **API/Docker:** Drop the removed `--no-dtls` flag from the `dogan-turn` coturn command in `docker-compose.yml` and `docker-compose.t3.yml`. coturn 4.19 removed the flag and leaves DTLS off by default, so the TURN container exited at startup and the local stack came up without a relay. API `3.0.2`.

## 3.0.1

### Added
- **Android:** Downscale telemetry JPEGs to a 640px long edge with quality-aware recompression before base64 upload; report jolt (smoothed linear acceleration) on the configured interval.
- **API:** `GET /images/:id/thumbnail`, `GET /devices/:id/last-image`, thumbnail generation on frame ingest, cabin-noise RMS→dB mapping for metrics charts, and persistence of telemetry `jolt`.
- **WebUI:** Gallery thumbnails with full-size lightbox, device last-frame panel with Asia/Tehran `YYYY-MM-DD HH:MM:SS` timestamps and polling refresh. Android `3.0.1` (versionCode 16), API `3.0.1`, WebUI `0.4.1`.

### Fixed
- **Noise/Jolt metrics:** Smoothed cabin microphone RMS and accelerometer readings on the phone; charts use dB instead of raw PCM RMS; jolt series populate from Android telemetry instead of staying at zero.

## 0.4.1

### Fixed
- **WebUI:** Preserve WHEP SDP line endings and prefer authenticated hls.js playback before native HLS fallback.

## 3.0.0

### Changed (breaking)
- **Streaming:** Replace LiveKit with **MediaMTX** (`bluenviron/mediamtx:1.21.4`). Android publishes over **WHIP**, the WebUI plays over **WHEP** with an **HLS** fallback (hls.js). WebRTC media uses a single ICE port `8189` (UDP, plus ICE-TCP on the same number). API `3.0.0`, Android `3.0.0` (versionCode 15), WebUI `0.4.0`.
- **Infra:** `dogan-livekit` container, `livekit.yaml`, `livekit.t3.yaml`, ports `7880`/`7881`/`50000-50050/udp` and the `dogan-livekit-vol` volume are gone. New `dogan-mediamtx` (`mediamtx.yml`) and `dogan-turn` (coturn `4.19`, TURN REST secret) containers; coturn replaces the LiveKit-embedded TURN behind `turns://dogan-turn.xaigrok.ir:443`.
- **API:** Auth stays in `dogan-api`. Stream endpoints keep their paths but return short-lived HS256 stream tokens plus WHIP/WHEP/HLS URLs instead of LiveKit JWTs: `POST /streaming/token`, `POST /webrtc/session` (`whip_url`), `GET /devices/:id/stream` (`whep_url`, `hls_url`). MediaMTX calls the new `POST /dogan/api/v1/mediamtx/auth` hook (`authMethod: http`) to validate token, path and action. `GET /webrtc/connections` adds `live`, `paths` and `media_server_reachable` from the MediaMTX control API. `GET /health` replaces `livekit_*` fields with `streaming_configured`, `streaming_webrtc_url`, `streaming_hls_url`, `streaming_warnings`. TURN credentials in `ice_servers` are now ephemeral (TURN REST).
- **Env:** removed `DOGAN_LIVEKIT_URL`, `DOGAN_LIVEKIT_PUBLIC_URL`, `DOGAN_LIVEKIT_API_KEY`, `DOGAN_LIVEKIT_API_SECRET`, `DOGAN_LIVEKIT_TOKEN_TTL`, `DOGAN_LIVEKIT_TURN_DOMAIN`, `DOGAN_LIVEKIT_TURN_EXTERNAL_TLS`, `DOGAN_LIVEKIT_ICE_SERVER_URLS`. Added `DOGAN_MEDIAMTX_WEBRTC_PUBLIC_URL`, `DOGAN_MEDIAMTX_HLS_PUBLIC_URL`, `DOGAN_MEDIAMTX_API_URL`, `DOGAN_STREAM_TOKEN_SECRET`, `DOGAN_STREAM_TOKEN_TTL`, `DOGAN_TURN_DOMAIN`, `DOGAN_TURN_EXTERNAL_TLS`, `DOGAN_TURN_SECRET`, `DOGAN_TURN_TTL`, `DOGAN_ICE_SERVER_URLS` (T3 overlay also `DOGAN_MEDIAMTX_ADDITIONAL_HOSTS`, `DOGAN_MEDIAMTX_AUTH_URL`).
- **Android:** LiveKit SDK removed; `WhipStreamer` publishes with `io.github.webrtc-sdk:android:144.7559.15` (relay-only ICE on the public 443 path when the API returns a TURN server). Default stream host `dogan-media.xaigrok.ir:443`.
- **WebUI:** `livekit-client` removed; native `RTCPeerConnection` WHEP player plus `hls.js` fallback with Bearer auth.

## 2.5.5

### Fixed
- **API:** Store telemetry JPEGs on disk when `dogan-cv` is down or misconfigured (previously frames were dropped silently after metrics save). Android `2.5.5`, API `2.5.5`.
- **Android:** Auto-connect when Watchman/Copilot starts (production T3), migrate legacy `armin`/`admin` credentials to fleet `dogan` login, clearer capture→enqueue→`POST /telemetry` logging, and embed base64 only when a JPEG exists.

## 2.5.4

### Fixed
- **Android:** Fleet registration on connect (`device_id` in auth + `POST /devices/register`), shared bearer token across clients (fewer auth bursts), telemetry upload failure logging, single-flight LiveKit publish (no duplicate `DUPLICATE_IDENTITY`), health-only LiveKit probe on connect (no extra `webrtc/session`), relay-only ICE only on `wss`/443 paths. Android `2.5.4`, API `2.5.4`.
- **API:** `EnsureDevice` on device login and `POST /devices/register`; WebRTC session fails loudly if device/session row cannot be saved.

## 2.5.3

### Added
- Commit the `dogan-cv` service, API CV client, and device settings intervals that were still only in the working tree. API `2.5.3`, Android `2.5.3`, WebUI `0.3.10`.

## 2.5.2

### Fixed
- Dogan Android LiveKit publisher forces **relay-only ICE** (`IceTransportsType.RELAY`) on every room connect while still using TURN/STUN from the API join response (LiveKit SDK merges an empty `rtcConfig.iceServers` with server ICE). Adds reconnect/retry logging for ICE and disconnect diagnostics. Android `2.5.2`.

## 2.5.1

### Changed
- WebUI Device page is a handset table (ID, name, OS, mode, location, battery with temperature, latency, last update, Unpair) with Stream, Last image, and Logs squares. Page does not scroll. WebUI `0.3.9`.

## 2.5.0

### Added
- `dogan-cv` container stores camera JPEGs and runs Pont vision. `dogan-api` calls it at `DOGAN_CV_URL`. Stack containers: `dogan-api`, `dogan-cv`, `dogan-webui`, `dogan-livekit`.

## 2.4.7

### Changed
- WebUI **Device** page (`/device`) replaces Dashboard: nav label, default route, and handset detail view only; `/dashboard` redirects. WebUI `0.3.8`.

### Fixed
- LiveKit stream connect failures: API health and stream endpoints expose LiveKit client URL warnings; TURN domain hints in `ice_servers`; WebUI maps `could not establish pc connection` to ICE/TURN diagnostics and logs signaling vs peer-connection stage.

## 2.4.6

### Changed
- WebUI dashboard auto-selects an online unit (and switches away from a stale offline selection) so LiveKit Play targets a publishing handset.

## 2.4.5

### Added
- WebUI dashboard **Devices** grid: Device, OS, Battery, Temp, Location, Mode, Latency, Last update (`YYYY-MM-DD HH:MM:SS`), and ID.
- API `GET /devices` includes latest telemetry snapshot fields and Android `operating_mode` for each listed unit.

## 2.4.4

### Added
- API `DELETE /devices/:id` removes a fleet unit and its telemetry, frames, WebRTC history, and queued actions.
- WebUI dashboard **Remove** control on each unit card (ops can drop endpoint-test devices such as `dogan-test-device`).

## 2.4.3

### Changed
- Dogan Android **2.4.3**: ships API 29–37 range (`minSdk` 29, `targetSdk` / `compileSdk` 37, AGP 9.1.1).

## 2.4.2

### Changed
- WebUI dashboard: beat-board layout with fleet ring, signal cards, stream log, and unit picker (`DashboardView`).

## 2.4.1

### Added
- WebUI **Logs** section (`/logs`): sign-in audit and WebRTC session history.
- API `GET /auth/login-logs` for recent `login_logs` rows (authenticated).

## 2.3.2

### Fixed
- WebUI gallery: load capture thumbnails with authenticated `fetch` + blob URLs because `GET /images/:id` requires a Bearer token and `<img>` cannot send one.

## 2.3.1

### Added
- `scripts/verify-dogan-turn.py`: TLS/SNI (level 1) + LiveKit TURN allocate via `turnutils_uclient` (level 2); wired into `test-endpoints-t3.sh`. Level 3 remains Watchman + WebUI Play.

## 2.3.0

### Added
- Public T3 443/TCP-only LiveKit path: `livekit.t3.yaml` + `docker-compose.t3.yml` (LiveKit-embedded TURN with `external_tls` for `dogan-turn.xaigrok.ir`), and HAProxy/DNS docs in `dogan-api/Docs/modules/public-443-subdomains.md`.

## 2.2.1

### Fixed
- Local LiveKit ICE: disable `use_external_ip` and advertise host LAN `node_ip` so Android emulator Watchman can complete media publish (STUN/public IP was unreachable from the AVD).

## 2.2.0

### Changed
- Android LiveKit publisher is Watchman-only; removed Copilot LiveKit switch and `copilot_live_stream_enabled` setting/sync.

## 2.1.1

### Fixed
- Android: CameraX still-capture finish (`unbindAll` / rebind) now runs on the main thread so Watchman/Copilot no longer crash with `Not in application's main thread`.
- Android: cabin-noise segment IDs continue from `MAX(id)` after process restart so audio monitoring no longer dies on `UNIQUE constraint failed: cabin_segments.id`.

## 2.1.0

### Added
- Android battery-related Settings: telemetry/upload intervals, ambient light toggle, sound monitoring toggle, motion sampling rate, Watchman/Copilot GPS accuracy, Copilot wake-lock and LiveKit switches (defaults preserve prior behavior).

## 2.0.1


### Fixed
- SQLite timestamp round-trip: store/scan RFC3339Nano (and migrate legacy Go `time.String()` values) so `GET /webrtc/connections` and `GET /devices/:id/telemetry` no longer 500.
- Local LiveKit signaling published on host `:7880`; default `DOGAN_LIVEKIT_PUBLIC_URL` is `ws://localhost:7880` for local WebUI Play.
- Android LiveKit publisher prefers Connectivity stream URL (e.g. `10.0.2.2:7880`) over the API public URL so the emulator can reach host LiveKit.

## 2.0.0

### Breaking
- dogan-api now uses SQLite (`file:/data/dogan.db` on the API volume) instead of PostgreSQL; `dogan-pgsql` Compose service and `pgx` are removed. Fresh empty DB on upgrade (no Postgres dump migration).

## [0.3.2] - 2026-11-16

### Changed
- Dashboard fits one viewport without page scroll: denser KPI/WebRTC/device chrome and a fill-height Telemetry + Camera split (`CameraPanel` `fill` mode; tighter non-scrollable `AppLayout` padding).

## [0.3.1] - 2026-11-16

### Changed
- Removed the global WebUI page header from AppLayout.
- Nested Metrics sidebar children for Battery, Battery Temperature, Noise, Jolt, Signal, Network Type, and Server-Phone Latency.
- Metric pages show history ranges (today, yesterday, this week, this month, last week, last month) via GET /devices/:id/metrics?range=.

## [0.3.0] - 2026-11-16

### Added

- Ops dashboard usable with **zero devices**: API health, LiveKit configured flag, fleet counts, gallery count, settings summary, and recent WebRTC sessions from the live API.
- `GET /health` now returns `livekit_configured`.
- `GET /webrtc/connections` accepts an optional `device-id` (omit to list recent sessions across all devices).

### Changed

- Admin WebUI no longer depends on `mock:api` / dummy devices; empty states tell operators to connect Android.
- Settings link added to the main sidebar.

### Removed

- `dogan-webui/scripts/mock-api.mjs` and the `mock:api` npm script.

## [0.2.0] - 2026-11-16

### Changed

- Dogan admin WebUI default theme switched from light Lot Signal to **Cursor Dark** (`data-theme="cursor-dark"`): `#181818` canvas, `#141414` chrome, `#81A1C1` primary, dark `theme-color`.
