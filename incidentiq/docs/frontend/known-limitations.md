# Known Limitations & Honest Verification Boundaries

## Intentionally Omitted Features (Not Supported in Backend API)

The following capabilities do not have backing REST endpoints in the Spring Boot backend (`docs/api/openapi.json`) and are therefore omitted cleanly rather than simulated with mock responses:
- **Password Recovery (Forgot/Reset Password)** — No unauthenticated reset token endpoint exists.
- **Server-Side Profile Editing (`PATCH /api/v1/users/me`)** — User profile identity is displayed read-only; display timezone and color-scheme preferences persist locally in `localStorage`.
- **Notification Archive** — Inbox supports read/unread state filtering, single mark-read, and bulk mark-all-read only.
- **Project-Wide Flat AI Analysis Feed** — `/projects/:projectId/analyses` aggregates project AI budget/usage KPIs (`ProjectAiController`) alongside an incident picker and inline RCA workspace because no flat project-wide `/analyses` list endpoint exists.
- **Live Webhook/Email "Test Send" & Runtime Service Health** — Observed service telemetry reflects persisted ingestion logs (`DashboardController`); active service registration does not imply runtime liveness.
- **HttpOnly Refresh Cookies** — Refresh token rotation uses JSON request/response payloads synced in `sessionStorage` while access tokens stay strictly in memory (`apiClient.ts`).

## Environment Verification Status

- Live Docker Compose + Playwright E2E browser re-verification and live LLM (OpenAI/Ollama) / SMTP execution are `BLOCKED` in this offline workspace where Docker Desktop daemon and model providers are unavailable.
- Existing backend unit + ArchUnit checks and frontend `tsc --noEmit` + Vitest + Vite production build are verified locally; see `delivery-report.md` for exact executed commands and counts.
