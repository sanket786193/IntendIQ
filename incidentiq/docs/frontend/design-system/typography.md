# Typography Specification

Typography configuration is defined in `frontend/tailwind.config.js` and `frontend/src/index.css` without external runtime CDN font blocking (preserving nginx `default-src 'self'` Content-Security-Policy compatibility).

## Font Stacks

- **Sans-Serif (`font-sans`)**: `'Geist', 'Geist Sans', 'Inter', ui-sans-serif, system-ui, -apple-system, 'Segoe UI', sans-serif`
- **Monospace (`font-mono`)**: `'Geist Mono', 'JetBrains Mono', ui-monospace, SFMono-Regular, Menlo, Consolas, monospace`

## Typographic Scale

| Element | Class / Token | Computed Size | Weight |
|---|---|---|---|
| Public Landing Hero | `text-4xl sm:text-5xl lg:text-[56px]` | `36px` – `56px` | `700` |
| Workspace Page Title (`PageHeader`) | `text-2xl sm:text-[26px]` | `24px` – `26px` | `700` |
| KPI Metric Values (`MetricCard`) | `text-[28px] tabular-nums` | `28px` | `600` |
| Section Headings (`h2`) | `text-sm sm:text-base` | `14px` – `16px` | `600` |
| Standard Body & Forms | `text-sm` | `14px` | `400` – `500` |
| Data Tables & Log Streams | `text-xs` | `12px` | `400` – `500` |
| Technical Metadata & References | `text-[11px] font-mono` | `11px` | `500` – `600` |

## Numeric & Code Conventions

- `.tabular-nums` (`font-variant-numeric: tabular-nums`) is enforced on timestamps, counters, MTTA/MTTR durations, pagination summaries, and service error rates so values never jitter horizontally.
- Incident references (`INC-*`), UUIDs, trace IDs, correlation IDs, detection rule expressions, and structured JSON payloads render strictly in `font-mono`.
