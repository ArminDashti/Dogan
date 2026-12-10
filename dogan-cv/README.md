# dogan-cv

Standalone, stateless vision container. It takes an **image** and a **prompt**
and returns the vision model's analysis. It stores nothing and needs no other
Dogan service — frame storage is the caller's job (`dogan-api` persists frames
itself and calls this service only to analyze them).

## Run standalone

```sh
cd dogan-cv
OPENCODE_GO_API_KEY=<pont-key> docker compose up -d --build
curl http://127.0.0.1:8090/health
```

Env: `OPENCODE_GO_API_KEY` (required for analysis), `OPENCODE_GO_BASE_URL`
(default `https://pont.xaigrok.ir/api/v1`), `OPENCODE_GO_MODEL`
(default `opencodego-glm-5.3-flash`), `OPENCODE_GO_PROMPT` (default prompt
used when a request sends none), `DOGAN_CV_PORT` (host port, default `8090`).

## API

### `GET /health`

`{"status":"ok","vision":true,"service":"dogan-cv"}` — `vision` is false when
no API key is configured (`POST /analyze` then returns 503).

### `POST /analyze`

Request JSON:

| Field       | Required | Meaning                                                        |
| ----------- | -------- | -------------------------------------------------------------- |
| `image`     | yes      | Base64 image bytes (a `data:` URL is also accepted).           |
| `prompt`    | no       | Instruction for the model; falls back to `OPENCODE_GO_PROMPT` or the built-in detection prompt. |
| `mime_type` | no       | Image MIME type (default `image/jpeg`).                        |
| `session_id`| no       | Forwarded to the upstream gateway as its session header.       |

Response `200`:

```json
{
  "analysis": "Two vehicles on a street.",
  "detections": [
    {"label": "car", "confidence": 0.9, "box": {"x_min": 10, "y_min": 20, "x_max": 300, "y_max": 400}}
  ],
  "model": "opencodego-glm-5.3-flash",
  "prompt": "<the prompt that was used>"
}
```

`detections` is parsed when the model replies with the detection JSON the
default prompt asks for; a plain-text reply returns the text as `analysis`
with an empty `detections` list. Errors: `400` invalid body / missing or
undecodable `image`, `502` upstream failure, `503` vision not configured.

Example:

```sh
curl -s http://127.0.0.1:8090/analyze \
  -H 'Content-Type: application/json' \
  -d "{\"image\":\"$(base64 -w0 frame.jpg)\",\"prompt\":\"How many cars are visible?\"}"
```
