# Dogan Web — Design System

**World:** Field Console  
**Mode:** Operate  
**Anti-reference:** generic dark admin (Inter, `#1e1e1e` + `#2563eb`), neon gaming dashboard, teal terminal clone

## Intent

An instrument-grade operations console for field infrastructure: graphite-green surfaces, signal-lime interactivity, amber for live attention, hazard-stripe accents and monospaced telemetry. Precision, density and scanability over decoration. Brand lives in the console chrome, numbered sections and signal colors — not glow or dashboard clutter.

## Color

| Role | Hex | Token |
|------|-----|-------|
| Background | `#080A09` | `--bg` |
| Background soft (rail) | `#0B0E0C` | `--bg-soft` |
| Surface | `#101412` | `--surface` |
| Raised | `#151A17` | `--surface-raised` |
| Inset | `#090C0A` | `--surface-inset` |
| Hover | `#1A211C` | `--surface-hover` |
| Border | `#232B26` | `--border` |
| Border strong | `#344038` | `--border-strong` |
| Text | `#E9EFE8` | `--text` |
| Muted | `#9AA79D` | `--muted` |
| Faint | `#77857B` | `--faint` |
| Signal / primary | `#C8F24E` | `--accent` |
| On primary | `#0A1003` | `--accent-ink` |
| Accent soft | `rgba(200,242,78,.09)` | `--accent-soft` |
| Accent line | `rgba(200,242,78,.30)` | `--accent-line` |
| Live / attention | `#FFB020` | `--signal` |
| Connected | `#5BE08F` | `--live` |
| Danger | `#FF6B6B` | `--danger` |
| Info | `#7DD3FC` | `--info` |
| Switch off | `#333B35` | `--switch-off` |

`color-scheme: dark`. `data-theme="field-console"`. Camera viewport stays near-black (`#040605`).

## Typography

- **UI:** Barlow (400–700)
- **Readings / labels:** IBM Plex Mono (400–600, tabular numerals)
- Body 15px / 1.5; page title ~1.35–1.7rem semibold, `-0.015em`; panel labels 10px uppercase, `0.18em`; stat values mono 1.1875rem
- Mono is used for every number, timestamp, ID, protocol and status label

## Shape & space

- Radius: 3px pills/swatches, 4px controls and panels, 6px maximum
- Rail: 15.25rem expanded / 4.35rem collapsed; off-canvas drawer ≤900px
- Masthead: 1.4rem × 2rem, hairline bottom border
- Background: 44px technical grid on `--bg`, low alpha
- Density: instrument cells, no marketing cards or hero blocks

## Components

- **Panels:** raised gradient over `--surface`, 1px border, no shadow
- **Panel head:** mono uppercase label + right meta / action
- **Buttons:** lime primary with dark ink; ghost with strong border; subtle raised; danger outline; 160ms transitions
- **Nav rail:** numbered sections (`01`–`06`), icon + label, active = lime text, accent wash and 2px left bar
- **Masthead:** kicker, title, subtitle, page actions, live Tehran clock chip
- **Stat cells:** inset surface, mono label and value
- **Tables:** mono headers, hairline rows, hover wash, mono timestamps
- **Pills:** uppercase mono status with dot; live, signal, danger, accent variants
- **Segmented control:** inset track, lime active segment
- **Switch:** 2.6rem track, lime when on
- **Video stage:** grid overlay, scan sweep while connecting, reticle empty state
- **Gallery:** 4:3 tiles, hover caption gradient, lightbox with mono bar
- **Settings:** sectioned panels with a sticky save bar and on-page index

## Motion

1. Content reveal on route entry (opacity + 5px rise, 400ms)
2. Amber live dot pulse; scan sweep while a stream connects
3. Rail width/transform and control transitions 160–240ms

Respect `prefers-reduced-motion`.

## Do not

- Emoji icons; nested links; layout-shifting hovers; invisible focus rings
- Generic dark+blue admin chrome, purple glow, glassmorphism
- Rounded pill clusters outside status/switch
- Marketing hero copy on Operate screens
