# Dogan API Endpoints

Base: `/dogan/api/v1`

JSON wire format is **snake_case** unless noted. Bearer token required except where Auth=No.

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | /auth | No | Login with Android `api_key` or admin username/password |
| POST | /auth/login | No | Web login (email/password) → JWT + user |
| GET | /auth/me | Yes | Current authenticated user |
| GET | /auth/login-logs | Yes | Recent sign-in attempts (`?limit=`, default 50) |
| POST | /auth/logout | Yes | Log out (204) |
| GET | /endpoints | No | List available API endpoints |
| GET | /health | No | Health check |
| POST | /telemetry | Yes | Android unified telemetry (metrics + optional frames) |
| POST | /frame | Yes | Upload camera frame (legacy) |
| GET | /last-frame | Yes | Latest frame metadata (`?device-id=`) |
| GET | /frame/image | Yes | Latest frame JPEG (`?device-id=`) |
| POST | /device-metrics | Yes | Submit metrics (legacy) |
| GET | /device-metrics | Yes | Latest metrics (`?device-id=`, legacy) |
| POST | /actions | Yes | Queue action for Android |
| GET | /actions/pending | Yes | Pending actions (`?device-id=`) |
| PUT | /actions/:id/ack | Yes | Acknowledge action |
| GET | /settings | Yes | Android flat map (`?device_id=`), web prefs (default/no query) |
| PUT | /settings | Yes | Upsert single `{platform,key,value}` setting |
| PATCH | /settings | Yes | Patch web preferences |
| GET | /sounds | Yes | Downloadable alert sounds for Android |
| GET | /sounds/:id | Yes | Download sound file |
| POST | /diagnostic-audio | Yes | Multipart cabin diagnostic WAV |
| GET | /devices | Yes | List registered devices |
| DELETE | /devices/:id | Yes | Remove a device and its stored telemetry and frames |
| GET | /devices/:id/telemetry | Yes | Live telemetry snapshot (web) |
| GET | /devices/:id/metrics | Yes | Metrics history for charts (web) |
| POST | /devices/:id/capture | Yes | Queue capture; return latest frame |
| GET | /devices/:id/last-image | Yes | Latest stored frame metadata for a device |
| GET | /images | Yes | Gallery image list |
| GET | /images/:id | Yes | Download gallery image |
| POST | /vision/analyze | Yes | Analyze a stored (`image_id`) or inline (`image_base64`) camera image with OpenCode Go |
| GET | /vision/latest | Yes | Latest OpenCode Go vision analysis (`?device-id=`) |

## Client base URLs

- **Web:** `VITE_API_BASE_URL` = `http://host:8080/dogan/api/v1`
- **Android:** server base URL must include `/dogan` (e.g. `http://host:8080/dogan`); client appends `/api/v1/...`

## Key payload notes

### GET /health

`status`, `timestamp`.

### POST /telemetry (Android)

`device_id`, `recorded_at`, `gps_location`, `gps_signal_quality`, `speed_kmh`, `network_signal_strength_dbm`, `network_type`, `cabin_noise_rms`, `battery_temperature_celsius`, `battery_percentage`, `rear_camera_frame_base64`, `front_camera_frame_base64`, `ambient_light_lux`, `server_latency_ms`, `device_ip_address`, `cpu_usage_percent`, `ram_usage_percent` (optional floats, 0–100)

### GET /devices/:id/telemetry (web)

`device_id`, `battery_percent`, `battery_temperature_celsius`, `noise_db`, `jolt`, `signal_strength`, `network_type`, `server_phone_latency_ms`, `server_web_latency_ms`, `recorded_at`

### POST /vision/analyze

Request: `device_id`, `image_id` (stored frame), `image_base64` (inline JPEG), `prompt` (optional; server default when empty). Either `image_id` or `image_base64` is required.

Response: `device_id`, `image_id`, `model`, `analysis`, `detections`, `analyzed_at`. `detections` lists objects the vision model found (people, vehicles, …) as `{label, confidence, box:{x_min, y_min, x_max, y_max}}` with box coordinates normalized to 0-1000 of image width/height. The default prompt asks for detections as JSON; a custom `prompt` may return plain text with an empty `detections` list. Errors: 400 invalid body / missing or unknown image, 502 upstream analysis failure, 503 when `OPENCODE_GO_API_KEY` is not configured.

### GET /vision/latest

Query `device-id` (required). Response: same shape as POST /vision/analyze. 400 when `device-id` is missing, 404 when the device has no analysis.

### PATCH /settings (web)

`notifications_enabled`, `temperature_unit`, `noise_alert_threshold_db`, `default_device_id`
