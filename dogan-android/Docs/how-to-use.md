# How to Use

Step-by-step guide for operating Dogan. No technical setup knowledge required beyond having a server address from your administrator.

## Before you begin

You will need:

1. An **Android phone** (Android 10 or newer) with a **rear camera**
2. The **Dogan app** installed on that phone
3. A **Dogan server** running and reachable from the phone (usually on your network or a hosted URL)

**Important:** The app is designed for a **physical phone**, not a typical emulator.

## First-time setup

### 1. Install and open the app

From a PC with USB debugging enabled on the phone:

- Windows: `.\install-on-phone-directly.ps1 -Launch`
- macOS/Linux: `./scripts/install-apk.sh --build --launch`

Then open Dogan. The main screen is the **Dashboard**: system state, Watchman/Copilot bay cards, recent activity, and Settings / Logs / Test tiles.

### 2. Grant permissions

When prompted, allow **Camera**, microphone, and location as requested.

### 3. Configure Connectivity

Tap **Settings → Connectivity** and enter:

- **Username / password** — defaults `armin` / `dogan123` (also in repo-root `credentials.txt`)
- **API URL** — Dogan server as `host:port` (default `dogan-api.xaigrok.ir:443`; local Docker example `192.168.1.10:8090`)

Above the Connect button you see **ping** and **API** status. The button itself is only **Connected** or **Disconnected**. The app starts **disconnected**; connect manually. Failures show an error near the button. Changes save automatically.

### 4. Pick a mode

On the Dashboard, tap the **Watchman** or **Copilot** bay to arm it. Activating Watchman starts monitoring. Tap the active bay again to return to **Standby**. Use the Settings tabs to tune detection, GPS accuracy and intervals.

## Daily operation

### While a mode is active

- CaptureService runs in the background with an ongoing notification.
- The camera opens only for each detection still (duty-cycle).
- Jolts and sharp sounds can raise alerts in Watchman.

### Stop monitoring

Tap the active bay on the Dashboard to return to **Standby**, which stops CaptureService.

## Recommended practices

| Practice | Reason |
|----------|--------|
| Keep the phone **plugged in** for long parking sessions | Sustains monitoring without draining the battery |
| Confirm **Connectivity** before leaving | Avoids silent upload failures |

## Troubleshooting (non-technical)

See [current-status-and-limitations.md](current-status-and-limitations.md) for known limits. Use **Diagnostics** for Internet / Server checks.
