# Responsive Layout Architecture

IncidentIQ supports narrow mobile viewports (`375px`), tablet widths (`768px`), and desktop engineering displays (`1440px+`).

## Breakpoint Strategy

- **Navigation (`AppShell.tsx`, `PublicShell.tsx`)**:
  - Desktop (`lg` >= `1024px`): Persistent collapsible `w-60` (`240px`) left sidebar in `AppShell` and full inline header navigation in `PublicShell`.
  - Mobile/Tablet (`< 1024px`): Slide-over mobile drawer with backdrop dismissal (`w-64` project selector + nav list) and minimum `36px` touch targets on `<button>` / `<select>` (`@media (max-width: 640px)` in `index.css`).
- **Operational Grids**:
  - Dashboard KPIs expand progressively: `grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6`.
  - Incident Investigation Workspace switches from single-column stacked panels to a balanced 12-column three-panel layout (`xl:col-span-4` tools/evidence, `xl:col-span-5` AI investigation & notes, `xl:col-span-3` audit timeline).
  - Data Tables (`DataTable`, `IncidentsListPage`, `LogExplorerPage`) wrap horizontally inside `overflow-x-auto` containers while `main, main * { min-width: 0; }` prevents viewport horizontal overflow.
