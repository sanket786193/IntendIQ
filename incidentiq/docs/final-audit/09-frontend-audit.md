# Phase 13 — Frontend Independent Audit

- **Audit Date**: 2026-12-10
- **Scope**: `incidentiq/frontend/` (`src/App.tsx`, `src/pages/*`, `src/lib/*`, `src/context/*`, `package.json`, `vite.config.ts`, `e2e/incidentiq.spec.ts`)
- **Automated Checks Used**: `tsc --noEmit -p tsconfig.app.json`, `vitest run` (`src/test/app.test.tsx`), `vite build`, `npm audit --json`. Live Chromium Playwright E2E against a running Spring Boot backend was **`BLOCKED`** (Docker offline AND `@playwright/test` absent from `package.json`).

---

## Route & Feature Inspection Summary

| Route | Component | API Integration & Auth | Phase 13 Findings & Fixes |
|---|---|---|---|
| `/` & `*` | Redirect to `/dashboard` / `NotFoundPage` | Redirects via `ProtectedRoute` or shows `404` card | Verified via `app.test.tsx`. |
| `/login`, `/register` | `AuthPages.tsx` | Real `POST /api/v1/auth/login` & `/register`, client Zod validation, single-flight refresh on `401` | Verified (`app.test.tsx`). |
| `/onboarding` | `OnboardingPage.tsx` | Creates first project, service & displays one-time API key | Clear real integration. |
| `/dashboard` | `DashboardOverviewPage.tsx` | Fetches real overview, trends, log-volume, service-summary, incidents + live `connectProjectSse` (Bearer header, no URL token) | Zero hardcoded mock stats; SSE header check tested (`app.test.tsx`). |
| `/incidents` | `IncidentsListPage.tsx` | Lists/creates incidents (`VIEWER` role hides creation) | **Fixed `DEF-P13-002`**: Replaced invalid `status=REOPENED` select option (HTTP 400) with valid `MERGED` and `REOPENED_ONLY` (`reopenedOnly=true`); covered in `app.test.tsx`. |
| `/incidents/:incidentId` | `IncidentDetailPage.tsx` | Lifecycle actions (`acknowledge`, `investigate`, `mitigate`, `resolve` with `rootCauseStatus`, `reopen`), comments, AI trigger, cited evidence, feedback | **Cleaned `DEF-P13-002`**: Removed unused `'REOPENED'` strings from status arrays; DTO fields verified (`analysisId`, `evidenceId`, `summary`). |
| `/logs` | `LogExplorerPage.tsx` | Keyset cursor search + log detail drawer | **Fixed `DEF-P13-003`**: Fixed blank `Service` column by joining `monitored_services` in backend SQL AND adding client `serviceNameMap` fallback. |
| `/services` | `ServicesAndCredentialsPage.tsx` | Service register & credential issue/revoke (`OWNER`/`MAINTAINER`), shows plaintext key once, renders `credentialId` & `maskedKey` | Clean; `VIEWER` hides mutations. |
| `/rules` | `DetectionRulesPage.tsx` | Lists rules, initializes defaults, runs dry-run 24h simulation (`startTime`/`endTime`) | **Fixed `DEF-P13-004`**: Added `mutError` state + `onError` + `<ErrorPanel>` so 403/500 failures no longer fail silently. |
| `/knowledge` | `KnowledgeBasePage.tsx` | Upload TXT/MD/PDF/DOCX, create text runbook, hybrid search + RRF/score view | File input cleared after selection; clean error/loading states. |
| `/analytics` | `AnalyticsPage.tsx` | Response SLA charts (`MTTD`, `MTTA`, `MTTM`, `MTTR`) & AI/RAG telemetry | Uses Recharts on real `dashboardApi` data (`charts-vendor` chunk `407.27 kB`). |
| `/notifications` | `NotificationsPage.tsx` | Inbox (`ALL`/`UNREAD`), `Mark Read`, `Mark All Read`, quiet hours preferences, `OWNER`/`MAINTAINER` webhook/Slack integrations & delivery retry | Clean error/empty/loading handling. |
| `/settings` | `ProjectSettingsPage.tsx` | Project metadata, AI/RAG toggles, member invite/role update/remove (`OWNER`-only controls) | Clean. |

---

## Remaining Frontend Gaps
1. **Unrunnable `npm run test:e2e` (`DEF-P13-005`, `P1`)**: `frontend/package.json` defines `"test:e2e": "playwright test"`, but `@playwright/test` and `playwright.config.ts` are not installed. Live multi-page browser E2E (`frontend/e2e/incidentiq.spec.ts`) remains **UNVERIFIED**.
2. **No Dedicated ESLint Config**: `"lint"` currently executes `tsc --noEmit -p tsconfig.app.json`.
3. **Runtime Dependency Advisory (`DEF-P13-006`, `P1`)**: `zod < 4.6.6` flagged `high` in `npm audit`.
