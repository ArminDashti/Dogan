# Design System Master File

> Aligned with `/DESIGN.md` (Field Console). Page overrides live in `design-system/pages/` when needed.

**Project:** Dogan Field Console  
**Category:** Field device operations  
**Mode:** Operate  

## Color Palette

| Role | Hex | CSS Variable |
|------|-----|--------------|
| Primary | `#C8F24E` | `--accent` |
| On Primary | `#0A1003` | `--accent-ink` |
| Signal | `#FFB020` | `--signal` |
| Background | `#080A09` | `--bg` |
| Background soft | `#0B0E0C` | `--bg-soft` |
| Surface | `#101412` | `--surface` |
| Raised | `#151A17` | `--surface-raised` |
| Inset | `#090C0A` | `--surface-inset` |
| Foreground | `#E9EFE8` | `--text` |
| Muted | `#9AA79D` | `--muted` |
| Faint | `#77857B` | `--faint` |
| Border | `#232B26` | `--border` |
| Border strong | `#344038` | `--border-strong` |
| Destructive | `#FF6B6B` | `--danger` |
| Live | `#5BE08F` | `--live` |

## Typography

- **UI:** Barlow
- **Mono:** IBM Plex Mono (telemetry, codes, labels)
- **Mood:** municipal, instrument-clear, calm, field-ready

## Spacing

| Token | Value |
|-------|-------|
| `--space-xs` | `4px` |
| `--space-sm` | `8px` |
| `--space-md` | `16px` |
| `--space-lg` | `24px` |
| `--space-xl` | `32px` |

## Style

Graphite-green control-room console: numbered nav channels, hairline panels, signal-lime interactivity, amber live attention, hazard-stripe accents and mono readings. High legibility, restrained chrome, no decorative dashboard clutter.

## Anti-Patterns

- Emojis as icons
- Nested interactive links
- Missing `cursor:pointer` on clickable controls
- Layout-shifting hovers
- Low-contrast text (`--faint` must stay ≥ 4.5:1 on surfaces)
- Instant state changes (use 150–300ms)
- Invisible focus states
- Generic dark Inter + blue admin look
