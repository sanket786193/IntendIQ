# Accessibility & Design Conformance

IncidentIQ targets WCAG 2.2 AA operational clarity across both dark (`#0B0F17`) and light themes:

- **Landmark & Skip Links**: `AppShell` provides a `Skip to main content` link targeting `<main id="main-content">`, distinct `<aside>`, `<nav aria-label="Primary|Mobile|Breadcrumb">`, and `<header>` regions.
- **Native Modal & Drawer Semantics**: `ConfirmDialog` and `EvidenceDrawer` use native HTML `<dialog>` (`showModal()`) supporting Escape key closure, backdrop cancellation, focus containment, and `aria-labelledby`/`aria-describedby`.
- **Non-Color Indicators**: `SeverityBadge` renders distinct Lucide vector icons alongside border styling and explicit text labels; `StatusBadge` pairs colored dot indicators with uppercase state labels; SSE connectivity shows live text status alongside indicator dots.
- **Accessible Charts**: `ChartContainer` wraps every analytics and dashboard Recharts graph with explicit unit captions and a keyboard-accessible `Data table` (`aria-expanded`) toggle rendering tabular `<table>` rows.
- **Form Labels & Validation**: Inputs bind explicit `<label htmlFor>` or `aria-label` attributes; form validation and server errors announce via `role="alert"`; background states announce via `role="status"` / `aria-live="polite"`.
- **Motion & Contrast**: `@media (prefers-reduced-motion: reduce)` disables animations/transitions; light-theme CSS overrides strengthen semantic blue, red, amber, and emerald contrast ratios (`#1d4ed8`, `#b91c1c`, `#b45309`, `#047857`). Automated Vitest checks verify modal/drawer/table accessibility attributes; full screen-reader and Lighthouse audits require browser runtime verification.
