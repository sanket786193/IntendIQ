# Initial Frontend Audit

Audit Date: 2026-12-14 / 2026-12-15  
Scope: `incidentiq/frontend/` (`React 18`, `TypeScript 5.7`, `Vite 6`, `Tailwind CSS 3.4`, `TanStack Query v5`, `TanStack Table v8`, `React Router v7`, `React Hook Form`, `Zod`, `Recharts`, `Vitest`, `Playwright`) cross-checked against `incidentiq/src/main/java/com/incidentiq/**/controller/*.java` and `docs/api/openapi.json`.

## Baseline Inventory

- Build & TypeScript baseline: `tsconfig.app.json` runs `tsc --noEmit` cleanly; `npm run lint` maps to `tsc --noEmit -p tsconfig.app.json`. `tsconfig.node.json` is excluded because duplicate `vite` type declarations exist under `vitest/node_modules/vite`.
- Initial defects & architectural gaps identified before remediation:
  1. Browser-blocking `window.confirm()` dialogs used across credential rotation/revocation, incident actions, rule actions, document deletion, indexing job management, and project archival.
  2. Cross-session project selection (`localStorage` `iiq_active_project`) not explicitly cleared upon logout or auth state loss.
  3. Cross-incident navigation in `IncidentDetailPage` retained draft comments, resolve notes, and active AI job polling IDs from the previous incident.
  4. Optional fields in `ServiceDetailPage` could not be cleared (`editDesc || serviceQuery.data?.description` fell back to stale values).
  5. `LegacyProjectRedirect` inspected `window.location.search`/`hash` instead of React Router `useLocation()`.
  6. Orphaned legacy files (`ProjectLink.tsx`, `Workspace.tsx`, `actions.tsx`, `filters.ts`) existed in `src/features/` without active callers.
  7. Incomplete UI wiring for existing backend endpoints: `IncidentCollaborationController.linkIncidents`, `KnowledgeController.updateDocument`, and `ProjectAiController`/`KnowledgeController` AI & RAG parameter editing.
  8. URL `keyword` back-navigation desync in `IncidentsListPage` and `initialTab` route prop desync in `ProjectSettingsPage`.
