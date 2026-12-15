# Spacing & Layout Grid System

IncidentIQ standardizes layout rhythm around a strict `4px` base spacing grid (`4, 8, 12, 16, 20, 24, 32, 48, 64` pixels).

## Layout Containers

- **Authenticated Shell (`AppShell.tsx`)**:
  - Desktop Sidebar Rail: `lg:w-60` (`240px`) fixed width when expanded; collapses cleanly on demand via local preference `compact-nav`.
  - Sticky Top Header: `h-14` (`56px`), containing sidebar toggle, breadcrumb trail, `⌘K` Command Palette trigger, SSE stream status pill, notification preview, quick theme toggle, and user sign-out menu.
  - Main Workspace Area: `p-4 sm:p-6` (`16px` mobile / `24px` desktop), constrained at `max-w-[1600px] mx-auto`.
- **Public Marketing & Docs Shell (`PublicShell.tsx`)**:
  - Header height `h-14`, container `max-w-7xl px-4 sm:px-6`.
  - Section vertical rhythm `py-12 lg:py-16` (`48px` – `64px`).

## Component Spacing Standards

| Component | Padding / Gap Token | Pixel Value |
|---|---|---|
| `PageHeader` bottom spacing | `pb-4` | `16px` |
| Page vertical section stack | `space-y-4` / `space-y-5` | `16px` – `20px` |
| Standard `Card` | `p-4` | `16px` |
| Compact toolbar controls | `.toolbar` (`gap-2`) | `8px` |
| Table cells (`DataTable`, `IncidentsListPage`) | `px-3.5 py-2.5` / `px-4 py-3` | `10–12px` vertical |
| Log console rows (`LogExplorerPage`) | `px-3 py-2` | `8px` vertical |
| Grid cards & dashboard charts | `gap-3` / `gap-4` | `12px` / `16px` |
