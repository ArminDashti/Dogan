# dogan-server

Go API server for Dogan Android/Web clients: REST image and telemetry transfer plus SQLite persistence.

## Docker

Build and run with Docker Compose (includes the CV service; SQLite file on the API volume):

```powershell
.\create-image.ps1
.\run-on-docker-local.ps1
```

Remote over SSH (config alias only):

```powershell
.\run-on-docker-server.ps1 --ssh-string=<alias>
```

Local API host port defaults to `8080` (override with `--internal-port`).

Compat: `build-docker-image.ps1` and `run-on-docker.ps1` still work; prefer the scripts above.

Default web login: username `admin`, password `admin@dogan.local`, email `admin@dogan.local` (see `internal/auth/credentials.go`).

Generate an embedded API token for Android client apps:

```bash
go run ./cmd/issue-token
```

Set the same value on the server as `DOGAN_EMBEDDED_API_TOKEN`.

## API

See `endpoints.md` for the endpoint list.

Base path: `/dogan/api/v1`

Health check: `GET http://localhost:8080/dogan/api/v1/health`

Browser web UI (e.g. `http://localhost:30808`) needs CORS. Defaults allow local web ports and `https://dogan.xaigrok.ir`. Override with `DOGAN_CORS_ALLOWED_ORIGINS`, or pass `--domain` on remote deploy to add `https://<domain>`.

Test with dummy data after Docker is running:

```powershell
.\scripts\test-dummy-data.ps1
```
