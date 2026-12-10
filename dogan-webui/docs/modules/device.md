# Device module

**Path:** `src/views/DeviceView.vue`

Device strip plus the latest camera capture and telemetry for the selected handset.

## Responsibilities

- Poll `GET /devices` every 5 seconds; the latest capture is checked through metadata only (`GET /devices/:id/last-image`) and its image blobs are downloaded once per new frame id — after **Capture now**, metadata is polled every second until a new id arrives (60s)
- Honor the Settings default device when present
- Show the device strip with status, name, short id, and battery
- Show the latest capture for the selected device and a **Capture now** control (`POST /devices/:id/capture`)
- Show the latest telemetry snapshot for the selected device
- Unpair calls `DELETE /devices/:id`

## Dependencies

- `fetchDevices`, `deleteDevice`, `fetchLatestDeviceImageMeta`, `fetchDeviceImageUrls`, `captureDeviceFrame`
- `AppLayout`, `ErrorAlert`

## Invariants

- Polling stops on component unmount
- Gallery blob URLs are revoked when the image changes or the view unmounts
- `/dashboard` redirects to `/device`
