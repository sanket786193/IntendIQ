# Component Guidelines

Reusable UI primitives live under `frontend/src/components/ui/` and `frontend/src/shared/components/`.

## Primary & Secondary Actions (`index.css`)

- **`.primary`**: Reserved for the single highest-priority commitment action per view (Sign In, Create Account, Trigger AI Investigation, Explore Live Demo, Save). Uses high-contrast inverted monochrome (`--primary` background, `--primary-foreground` text) with crisp `150ms` opacity hover feedback.
- **`.secondary`**: Default action button style for navigation, filtering, dry-run simulation, and secondary lifecycle transitions. Styled with `border-border bg-secondary text-fg` and `hover:bg-accent`.
- **`.danger`**: Restricted to irreversible or high-impact state changes (delete document, revoke key, reopen incident).

## Operational Badges (`Badges.tsx`)

- **`SeverityBadge`**: Pairs a Lucide geometric icon (`OctagonAlert`, `AlertTriangle`, `AlertCircle`, `Info`) with semantic tinting so severity never depends on color alone.
- **`StatusBadge`**: Uses monochrome pills (`bg-elevated border-border`) for informational/inactive/completed states (`MITIGATED`, `MERGED`, `READ`, `UNREAD`, `STALE`) and restrained semantic borders strictly for alert (`OPEN`, `FAILED`), in-progress (`INVESTIGATING`, `RUNNING`), and confirmed resolution (`RESOLVED`, `INDEXED`, `VERIFIED`).
- **`RoleBadge`**: Strictly monochrome across `OWNER`, `MAINTAINER`, `RESPONDER`, and `VIEWER`.

## Overlays & Interactive Feedback

- **`ConfirmDialog` & `EvidenceDrawer`**: Built on native HTML `<dialog>` (`showModal()`) with backdrop click/Escape handling and `aria-labelledby` / `aria-describedby`.
- **`CommandPalette`**: Mounted globally inside `AppShell.tsx`, listening for `Cmd/Ctrl + K` with keyboard arrow navigation and live filtering across routes, projects, theme switching, and incident/log keyword shortcuts.
- **`LoadingPanel` / `SkeletonRows` / `EmptyPanel` / `ErrorPanel`**: Provide explicit `role="status"` and `role="alert"` boundaries to distinguish empty telemetry (`0` results) from failed API requests.
