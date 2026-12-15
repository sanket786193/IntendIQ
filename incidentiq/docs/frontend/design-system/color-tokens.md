# Color Tokens Specification

All colors are centralized in `frontend/src/index.css` via CSS custom properties and exposed to Tailwind utilities in `frontend/tailwind.config.js`. Theme resolution is controlled dynamically by `ThemeContext.tsx` using `<meta name="color-scheme" content="dark|light|light dark">`.

## Dark Theme (Default)

| Token | Hex Value | Usage |
|---|---|---|
| `--background` | `#09090B` | Primary viewport canvas (`bg-canvas`, `bg-background`) |
| `--foreground` | `#FAFAFA` | Primary body & heading ink (`text-fg`, `text-foreground`) |
| `--card` | `#141414` | Primary card & table containers (`bg-surface`, `bg-card`) |
| `--card-foreground` | `#FAFAFA` | Card foreground text |
| `--secondary` | `#1C1C1C` | Secondary buttons & interactive inputs (`bg-elevated`, `bg-secondary`) |
| `--muted` | `#18181B` | Subtle table headers & muted surface blocks |
| `--muted-foreground` | `#A1A1AA` | Labels, metadata, timestamps (`text-muted`) |
| `--accent` | `#262626` | Active navigation & Command Palette hover highlight |
| `--border` | `#27272A` | Standard `1px` dividers & component outlines |
| `--primary` | `#FFFFFF` | Primary monochrome CTA background (`.primary`) |
| `--primary-foreground` | `#09090B` | Primary CTA ink |
| `--sidebar` | `#0C0C0E` | Navigation rail & sticky public chrome |
| `--ring` | `#A1A1AA` | Keyboard focus ring (`:focus-visible`) & strong borders |

## Light Theme

| Token | Hex Value | Usage |
|---|---|---|
| `--background` | `#FFFFFF` | Primary light canvas |
| `--foreground` | `#09090B` | Primary ink |
| `--card` | `#FFFFFF` | Light surface cards |
| `--card-foreground` | `#09090B` | Card ink |
| `--secondary` | `#F4F4F5` | Secondary buttons & elevated inputs |
| `--muted` | `#F4F4F5` | Subdued fills |
| `--muted-foreground` | `#71717A` | Secondary labels & metadata |
| `--accent` | `#F0F0F0` | Active sidebar items & hovered rows |
| `--border` | `#E4E4E7` | Crisp `1px` borders |
| `--primary` | `#09090B` | Dark inverted primary button background |
| `--primary-foreground` | `#FFFFFF` | Primary button ink |
| `--sidebar` | `#FAFAFA` | Light sidebar & header rail |
| `--ring` | `#71717A` | Focus ring & emphasized outline |

## Operational Status Tokens (Semantic Only)

- `--critical`: `#EF4444` (`CRITICAL`, `FATAL`, `ERROR`, failed delivery)
- `--high`: `#F97316` (`HIGH` severity)
- `--medium`: `#EAB308` (`MEDIUM` severity, `WARN`, retry queued)
- `--low`: `#A1A1AA` dark / `#52525B` light (neutral monochrome low-impact signal)
- `--success`: `#22C55E` (`RESOLVED`, `INDEXED`, `VERIFIED`, `SENT`, live SSE indicator)
