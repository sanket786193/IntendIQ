# Component Library

Reusable UI building blocks live in `src/components/ui/` and `src/shared/components/`:

| Component | Location | Capabilities & Accessibility |
| --- | --- | --- |
| `ConfirmDialog` | `src/shared/components/ConfirmDialog.tsx` | Native `<dialog>` (`showModal()`), Escape & backdrop dismissal, `aria-labelledby`/`aria-describedby`, `danger` vs `primary` confirmation actions |
| `EvidenceDrawer` | `src/shared/components/EvidenceDrawer.tsx` | Slide-over `<dialog>` displaying cited `AnalysisEvidence` (type, source UUID, timestamp, XSS-safe inert `<pre>` excerpt) |
| `DataTable` | `src/shared/components/DataTable.tsx` | TanStack Table wrapper with `aria-sort` column toggles, compact density, and responsive horizontal scroll |
| `ChartContainer` | `src/shared/components/ChartContainer.tsx` | Standardized Recharts panel with units, empty state, and `aria-expanded` "Data table" toggle for screen readers & keyboard inspection |
| `CodeBlock` & `CopyButton` | `src/shared/components/CodeBlock.tsx` | Syntax-labeled monospace block + clipboard button with instant `Copied` state feedback |
| `JsonViewer` | `src/shared/components/JsonViewer.tsx` | Formatted JSON payload inspector with copy control for log attributes & webhook deliveries |
| `SeverityBadge`, `StatusBadge`, `LogLevelBadge`, `RoleBadge`, `MetricCard`, `Card` | `src/components/ui/Badges.tsx` | Semantic color + icon + uppercase text badges, tabular KPI cards |
| `PageHeader`, `PaginationBar`, `LoadingPanel`, `SkeletonRows`, `EmptyPanel`, `ErrorPanel` | `src/components/ui/DataState.tsx` | Consistent headers, `role="status"` loading spinners, `role="alert"` error banners with retry callbacks |
| `ToastProvider` | `src/app/providers/ToastContext.tsx` | Floating `aria-live="polite"` notifications |
