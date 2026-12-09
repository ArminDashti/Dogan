# Dogan Web

Vue 3 SPA for monitoring Dogan edge devices: sign in, view live telemetry, request camera captures, browse captured images, and manage preferences.

## Stack

- Vue 3, Vite, TypeScript
- Vue Router + Pinia (auth session)
- Tailwind CSS
- Bricolage Grotesque + IBM Plex Mono (Google Fonts)
- PWA via `vite-plugin-pwa` (installable; static asset precache; API calls stay network-only)

## Entry points

- Dev: `npm run dev` → `http://localhost:5173`
- Build: `npm run build` → `dist/` (includes `manifest.webmanifest`, `sw.js`)
- Preview PWA: `npm run preview` then Chrome DevTools → Application → Manifest / Service Workers
- API base URL: `VITE_API_BASE_URL` (default `http://localhost:8080/dogan/api/v1`)
- Docker image: `.\create-image.ps1`
- Docker local: `.\.armin\docker-scripts\run-on-docker-local.ps1` → `http://localhost:8083`
- Docker remote (SSH): fill YAML then `.\.armin\docker-scripts\run-on-docker-server.ps1`

## Primary flow

1. User signs in at `/login`.
2. Device at `/device` shows device telemetry, the latest capture, and a capture control.
3. Gallery and settings available via sidebar navigation.
