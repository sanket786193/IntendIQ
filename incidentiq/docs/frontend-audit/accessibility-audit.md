# Accessibility Audit (WCAG 2.2 AA)

| Check Area | Implementation Status | Notes |
|---|---|---|
| Keyboard navigation & focus rings | Implemented | Global `:focus-visible` `2px solid var(--accent-primary)` outline in `src/index.css`; native `<button>`, `<a>`, `<select>`, `<dialog>` controls |
| Skip navigation & ARIA landmarks | Implemented | `Skip to main content` link targeting `<main id="main-content">`; distinct `<aside>`, `<header>`, `<nav aria-label="...">` regions |
| Modal & drawer focus containment | Implemented & Tested | `ConfirmDialog` and `EvidenceDrawer` wrap native HTML `<dialog>.showModal()` with Escape dismissal and `aria-labelledby`/`aria-describedby` |
| Non-color severity & status indicators | Implemented | `SeverityBadge` renders distinct Lucide SVG icons (`OctagonAlert`, `AlertTriangle`, `AlertCircle`, `Info`) + uppercase text labels; `StatusBadge` pairs colored dot + text |
| Accessible chart alternatives | Implemented & Tested | `ChartContainer` provides unit subtitles and keyboard-accessible `Data table` (`aria-expanded`) toggle rendering `<table>` equivalents |
| Dynamic status & error announcements | Implemented & Tested | Errors announce via `role="alert"`; loading & toast messages use `role="status"` / `aria-live="polite"` |
| Reduced motion & contrast | Implemented | `@media (prefers-reduced-motion: reduce)` disables animations; light theme overrides enforce contrast-safe blue/red/amber/emerald shades |
| Automated runtime `axe-core` / Screen reader | Not Run | `axe-core` is not installed offline; full live AT verification requires browser + assistive technology inspection |
