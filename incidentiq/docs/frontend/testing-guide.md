# Frontend Testing Guide

## Unit, Component & Security Tests (Vitest + React Testing Library)

From `incidentiq/frontend`:

```bash
npm ci
npm run typecheck
npm run test
npm run build
```

Test suites live under `src/test/`:
- `app.test.tsx` — Token rotation single-flight lock, `Authorization: Bearer` header SSE parsing (no query-string token leakage), form validation, ISO time window simulation payload, 404/unauthenticated routing, and `reopenedOnly=true` incident filtering.
- `workflows.test.tsx` — Revoke credential `POST` scoping, URL query encoding, `LATENCY_THRESHOLD` rule wizard payload shaping, XSS-safe evidence citations, and exponential backoff SSE reconnection.
- `ui-workflows.test.tsx` — Cross-project/VIEWER 403 route isolation, native `<dialog>` `ConfirmDialog` cancellation & execution gating, `EvidenceDrawer` XSS safety, `ChartContainer` accessible `aria-expanded` data-table mode, and legacy `/dashboard` → `/projects/:id/overview` resolution.

## Live End-to-End Tests (Playwright)

Playwright tests live in `e2e/incidentiq.spec.ts` and require a running Spring Boot backend (`http://localhost:8080`), PostgreSQL, pgvector, and Kafka broker:

```bash
npx playwright install chromium
npm run test:e2e
```
