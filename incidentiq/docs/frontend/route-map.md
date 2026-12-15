# Route Map

All workspace URLs support canonical tenant-scoped deep linking under `/projects/:projectId/*`, enforced by `ProjectScopeGuard` before rendering views.

## Public Routes

- `/login` — Email/password login form with show/hide password toggle and Zod validation.
- `/register` — User registration form enforcing password policy (`>= 12 chars`, uppercase + digit).

## Protected Global & Account Routes

- `/` — Redirects to `/dashboard` (resolves via active project to `/projects/:projectId/overview`).
- `/onboarding` — Resumable 8-step setup wizard (account, project, service, API key, SDK snippets, first-log verification polling, default rules, dashboard).
- `/projects` — Multi-project directory: create, switch active project, archive, restore.
- `/notifications` — Cross-project/active-project inbox, read/unread filters, mark read, mark all read, quiet hours preferences.
- `/settings/profile`, `/settings/security`, `/settings/notifications` — Profile & timezone selector, password change (revokes sessions on success), notification preferences.
- `/forbidden` — 403 Forbidden screen on unauthorized project access or insufficient role.

## Canonical Project-Scoped Routes (`/projects/:projectId/...`)

| Route | Component | Minimum Role |
| --- | --- | --- |
| `/projects/:projectId/overview` | `DashboardOverviewPage` | `VIEWER` (`ResponseMetrics` KPIs) / `MAINTAINER` (full `DashboardOverview`) |
| `/projects/:projectId/incidents` | `IncidentsListPage` | `VIEWER` (read) / `RESPONDER` (create & transition) |
| `/projects/:projectId/incidents/:incidentId` | `IncidentDetailPage` | `VIEWER` (read) / `RESPONDER` (triage, comments, AI trigger, postmortem) |
| `/projects/:projectId/logs` | `LogExplorerPage` | `VIEWER` |
| `/projects/:projectId/services` | `ServicesAndCredentialsPage` | `VIEWER` (list) / `MAINTAINER` (register, keys) |
| `/projects/:projectId/services/:serviceId` | `ServiceDetailPage` | `VIEWER` (Overview, Logs, Incidents, Rules) / `MAINTAINER` (Credentials, Settings) |
| `/projects/:projectId/detection-rules` | `DetectionRulesPage` | `VIEWER` (list) / `MAINTAINER` (create, edit, simulate, enable/disable/suppress/archive) |
| `/projects/:projectId/analyses` | `AiInvestigationsPage` | `VIEWER` (incident RCA inspect) / `MAINTAINER` (usage telemetry & budget) |
| `/projects/:projectId/knowledge` | `KnowledgeBasePage` | `VIEWER` (search, read) / `RESPONDER` (upload/create) / `MAINTAINER` (verify/reindex/delete) |
| `/projects/:projectId/knowledge/:documentId` | `KnowledgeDocumentDetailPage` | `VIEWER` (versions, chunks) / `MAINTAINER` (verify, reindex, delete) |
| `/projects/:projectId/analytics` | `AnalyticsPage` | `VIEWER` / `MAINTAINER` (AI telemetry) |
| `/projects/:projectId/integrations` | `NotificationsPage` (`integrations`) | `OWNER` or `MAINTAINER` (`ProjectScopeGuard requiresManage`) |
| `/projects/:projectId/settings`, `/settings/members` | `ProjectSettingsPage` | `VIEWER` (theme/audit/read) / `MAINTAINER` (edit, AI/RAG) / `OWNER` (members, transfer) |

## Legacy Redirect Aliases

`/dashboard`, `/incidents`, `/incidents/:incidentId`, `/logs`, `/services`, `/services/:serviceId`, `/rules`, `/analyses`, `/knowledge`, `/analytics`, `/integrations`, `/settings`, and `/profile` automatically resolve via `LegacyProjectRedirect` into the active project's canonical route while preserving query parameters and `#hash` fragments.
