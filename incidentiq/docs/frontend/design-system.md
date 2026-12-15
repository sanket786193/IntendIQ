# Design System

IncidentIQ uses semantic CSS custom properties in `src/index.css` paired with utility classes in `tailwind.config.js` so dark and light themes remain cohesive with WCAG 2.2 AA contrast ratios.

## Semantic Tokens

| Token | Dark Default (`#0B0F17`) | Light Mode | Purpose |
| --- | --- | --- | --- |
| `--bg-canvas` | `#0B0F17` | `#F1F5F9` | Root viewport background |
| `--sidebar` | `#0F141F` | `#F8FAFC` | Persistent primary navigation rail |
| `--bg-surface` | `#141B27` | `#FFFFFF` | Cards, panels, tables, and drawers |
| `--bg-elevated` | `#1B2432` | `#F8FAFC` | Secondary controls, table headers, hover surfaces |
| `--border-subtle` | `#263244` | `#E2E8F0` | Structural borders and dividers |
| `--accent-primary` | `#4F8EF7` | `#2563EB` | Interactive links, active states, focus rings |
| `--text-primary` | `#E6EDF5` | `#0F172A` | Primary headings and body copy |
| `--text-muted` | `#94A3B8` | `#475569` | Secondary metadata and captions |
| `--critical` / `--high` / `--medium` / `--low` / `--success` | `#EF4444` / `#F97316` / `#EAB308` / `#3B82F6` / `#22C55E` | Contrast-tuned in light CSS rules | Severity and operational status indicators |

## Operational UI Standards

- **Typography**: Inter UI sans-serif + JetBrains Mono (`font-mono`) for UUIDs, trace IDs, correlation IDs, stack traces, log messages, and code snippets. Numeric metrics enforce `tabular-nums`.
- **Non-Color Semantics**: `SeverityBadge` pairs border/tint colors with distinct icons (`OctagonAlert`, `AlertTriangle`, `AlertCircle`, `Info`) and explicit text labels. `StatusBadge` pairs colored dots and borders with uppercase state names.
- **No Blocking Native Popups**: Destructive or state-changing confirmations render inside `ConfirmDialog` using the native HTML `<dialog>` `showModal()` API rather than `window.confirm()`.
- **Font CSP Safety**: Font families intentionally rely on local system fallbacks without loading external font CDNs, maintaining strict `default-src 'self'` Nginx Content Security Policy compliance.
