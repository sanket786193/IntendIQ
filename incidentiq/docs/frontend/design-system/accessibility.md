# Accessibility Specification

Accessibility controls are built into HTML semantics, CSS rules, and component contracts rather than bolted on afterward.

## Verified Mechanisms

1. **Landmark & Document Structure**:
   - Explicit `<header>`, `<nav aria-label="Primary|Mobile|Breadcrumb|Public navigation">`, `<main id="main-content">`, and `<aside>` regions.
   - Skip-to-content link rendered at the top of `AppShell` (`Skip to main content`).
2. **Keyboard Focus & Overlays**:
   - Global `:focus-visible` outline (`2px solid var(--ring)` with `2px` offset) ensures high visibility on dark (`#A1A1AA` on `#09090B`) and light (`#71717A` on `#FFFFFF`) backgrounds.
   - `ConfirmDialog`, `EvidenceDrawer`, `CommandPalette`, and Landing screenshot lightbox all use native HTML `<dialog>` with Escape cancellation and explicit close buttons.
   - `CommandPalette` binds `Cmd/Ctrl + K` and supports `ArrowUp`, `ArrowDown`, `Enter`, and `Escape` within `role="listbox"`.
3. **Non-Color Operational Indicators**:
   - `SeverityBadge` pairs icon shape (`OctagonAlert`, `AlertTriangle`, `AlertCircle`, `Info`) + uppercase label + border tint.
   - `StatusBadge` pairs status dot/border + uppercase text.
   - Recharts `AreaChart` separates total vs error logs via dashed stroke (`4 3`).
4. **Live Regions & Screen-Reader Contracts**:
   - Async error banners (`ErrorPanel`) use `role="alert"`.
   - Loaders (`LoadingPanel`) and background AI job banners use `role="status"` and `aria-live="polite"`.
   - `ToastProvider` applies `role="alert"` for errors and `role="status"` inside an `aria-live="polite"` region.
   - `ChartContainer` exposes toggleable accessible HTML `<table>` views for every visualization.
5. **Reduced Motion**:
   - `@media (prefers-reduced-motion: reduce)` in `index.css` disables CSS transitions and animations globally.
