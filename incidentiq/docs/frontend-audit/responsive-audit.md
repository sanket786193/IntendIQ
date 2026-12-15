# Responsive & Accessibility Audit

## Responsive Layout Verification

- `AppShell` provides a collapsible desktop rail (`lg:w-60`) and mobile slide-over drawer (`lg:hidden`) with responsive grid breakpoints (`grid-cols-1`, `sm:`, `md:`, `lg:`, `xl:`).
- `main, main * { min-width: 0; }` and `overflow-x-auto` table wrappers inside `DataTable` and module cards prevent horizontal overflow on narrow viewports while preserving tabular numeric density.
- Live responsive pixel verification (`1920`, `1440`, `1280`, `1024`, `768`, `390`, `375`) via Playwright was previously sampled on Log Explorer (`docs/frontend/mobile-logs.png`) and remains `BLOCKED` for full all-screen re-capture offline because Docker Desktop daemon is inactive.

## WCAG 2.2 AA Verification Controls

- **Semantic Landmarks & Skip Links**: `<a href="#main-content">Skip to main content</a>`, `<aside>`, `<header>`, `<nav aria-label="...">`, `<main id="main-content">`.
- **Native Dialogs**: `ConfirmDialog` and `EvidenceDrawer` use `<dialog>.showModal()` with Escape cancellation, backdrop dismiss, `aria-labelledby`, and `aria-describedby`.
- **Non-Color Indicators**: `SeverityBadge` renders Lucide icons + uppercase severity labels; `StatusBadge` pairs indicator dots + text states.
- **Accessible Charts**: `ChartContainer` implements `aria-expanded` `Data table` toggles rendering clean HTML `<table>` equivalents.
- **Reduced Motion**: `@media (prefers-reduced-motion: reduce)` disables CSS animations and transitions.
- **Verified Automated Checks**: Vitest/RTL checks verify `aria-expanded` toggle, `<dialog>` cancellation/confirm gating, `aria-pressed`, form error `role="alert"` semantics, and keyboard-focusable controls. Full screen-reader (NVDA/VoiceOver) and automated `axe-core` runtime scans were not run here (`axe-core` is not installed).
