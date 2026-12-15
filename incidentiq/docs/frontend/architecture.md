# Frontend Architecture

The IncidentIQ SPA lives under `incidentiq/frontend` and is built with React 18, TypeScript (strict mode), Tailwind CSS, Vite 6, React Router 7, TanStack Query 5, TanStack Table 8, React Hook Form + Zod, Lucide Icons, and Recharts.

## Directory Structure

| Directory / File | Responsibility |
| --- | --- |
| `src/App.tsx`, `src/main.tsx` | Application providers, protected route gates, lazy code-splitting, and error boundaries |
| `src/app/ProjectScopeGuard.tsx` | Tenant membership guard (`/projects/:projectId/*`), role gating (`requiresManage`), and legacy shortcut redirects |
| `src/app/providers/ToastContext.tsx` | Accessible `aria-live="polite"` toast notification provider |
| `src/components/layout/AppShell.tsx` | Persistent responsive sidebar, mobile drawer, breadcrumb header, project switcher, SSE indicator, inbox popover, and theme toggle |
| `src/components/ui/` | `Badges.tsx` (icon + text `SeverityBadge`, `StatusBadge`, `LogLevelBadge`, `RoleBadge`, `MetricCard`, `Card`), `DataState.tsx` (`PageHeader`, `PaginationBar`, `LoadingPanel`, `SkeletonRows`, `EmptyPanel`, `ErrorPanel`), `ErrorBoundary.tsx` |
| `src/shared/components/` | `ConfirmDialog.tsx` (`<dialog>` `showModal()` confirmation), `EvidenceDrawer.tsx`, `DataTable.tsx`, `CodeBlock.tsx`, `JsonViewer.tsx`, `ChartContainer.tsx` (with accessible data-table toggle) |
| `src/shared/hooks/`, `src/shared/utils/` | `useProjectPath.ts`, `useDebouncedValue.ts`, `format.ts` |
| `src/pages/` | Primary feature screens (`AuthPages`, `OnboardingPage`, `DashboardOverviewPage`, `IncidentsListPage`, `IncidentDetailPage`, `LogExplorerPage`, `ServicesAndCredentialsPage`, `ServiceDetailPage`, `DetectionRulesPage`, `KnowledgeBasePage`, `AnalyticsPage`, `NotificationsPage`, `ProjectSettingsPage`) |
| `src/features/` | Domain feature modules (`analysis/AiInvestigationsPage`, `knowledge/KnowledgeDocumentDetailPage`, `projects/ProjectsDirectoryPage`, `settings/UserAccountSettingsPage`, `auth/ErrorPages`, `Investigation`, `Rules`, `Service`, `Connect`, `DocumentPreview`, `History`, `InboxPreview`) |
| `src/context/`, `src/hooks/`, `src/lib/` | `AuthContext`, `ProjectContext`, `ThemeContext`, `useProjectSse`, `apiClient`, `endpoints`, `queryClient`, `sseClient` |
| `src/types/` | Handwritten UI contracts (`api.ts`) + generated OpenAPI declarations (`openapi.d.ts` via `npm run generate:api`) |
| `src/test/`, `e2e/` | Vitest component/security/workflow tests (`app.test.tsx`, `workflows.test.tsx`, `ui-workflows.test.tsx`) and Playwright live-stack E2E suite |
