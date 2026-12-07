# Dogan Android — Design System

**World:** Cursor Dark (shared with the Dogan web Control Center)
**Mode:** Operate
**Anti-reference:** Prior Lot Signal teal hub (`#0B6E4F`), generic Dark+ blue admin (`#1e1e1e` / `#2563eb`), purple glow

## Intent

Field-device console for arming a phone as a Watchman or Copilot unit. Near-black surfaces, Nord-blue primary, amber for live attention. Precision and scanability over expression; the brand lives in the Dogan wordmark, mono readings and signal color — not decoration.

## Color (Compose tokens in `ui/theme/Theme.kt`)

| Role | Hex | Token |
|------|-----|-------|
| Background | `#181818` | `Bg` / `dogan_surface` |
| Surface | `#141414` | `Surface` |
| Raised panel | `#1C1C1C` | `Raised` |
| Raised high | `#232323` | `RaisedHigh` |
| Border | `#2E2E2E` | `Border` |
| Text | `#F0F0F0` | `Text` |
| Muted | `#B3F0F0F0` | `Muted` |
| Primary | `#81A1C1` | `Accent` |
| On primary | `#191C22` | `OnAccent` |
| Accent wash | `#2681A1C1` | `AccentSoft` |
| Signal / attention | `#C9780E` | `Signal` |
| Live / pass | `#3FA266` | `Live` |
| Danger | `#E34671` | `Danger` |
| Switch off | `#39393D` | `SwitchOff` |
| Switch on | `#34C759` | `SwitchOn` (Material track) |

## Typography

- **UI:** Bricolage Grotesque (400 / 600 / 700) via the Material type scale
- **Readings / status:** IBM Plex Mono Medium for link, ping, mode, log lines and timestamps
- Dogan wordmark uses Display Large with tight tracking; section labels are 10–11sp uppercase with wide tracking

## Shape & space

- Radius: 8dp panels, 6dp controls and tabs (no pill clusters except status chips)
- Page padding: 20dp; panel padding 16dp; bay cards min height 96dp
- Atmosphere: flat tonal panels, 1dp border, no shadows; solid background

## Components

- **Panels:** raised fill + 1dp border, no shadow
- **Mode bays:** icon tile + title + status (`ARMED` / `IDLE`); selected = accent wash + accent border; tapping the active bay returns to Standby
- **Status pill:** mono uppercase label + dot; live green, signal amber, danger pink, muted grey
- **Settings tabs:** horizontally scrollable chips; active = accent fill with dark label
- **Inputs:** dark surface, 1dp border, accent focus ring, mono text, debounced auto-save
- **Buttons:** accent fill with dark label; destructive action uses danger fill
- **Diagnostics cards:** panel per check with PASS / FAIL pill and mono detail line

## Motion

1. Default Compose state transitions; no custom choreography
2. Snackbar for transient connection feedback

## Do not

- Teal/green admin skins, Inter as brand face, purple accents, glow, cream+serif+terracotta
- Emoji icons; whole-screen red/green paints as the only status signal
- Bottom navigation or hero marketing clutter on Operate screens
- Any live-stream, WHIP, WHEP, WebRTC or streaming-status surface in the Android app
