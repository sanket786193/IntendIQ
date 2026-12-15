# Frontend Test Results

Execution Timestamp: 2026-12-15 (`task-1429`)  
Working Directory: `c:\Second-Project\incidentiq\incidentiq\frontend`

## Automated Commands Executed

| Command | Exit Code | Scope & Measured Output |
|---|---:|---|
| `npm run typecheck` (`tsc --noEmit -p tsconfig.app.json`) | `0` | Zero strict TypeScript errors across all `src/**/*.{ts,tsx}` modules (`noUnusedLocals`, `noUnusedParameters`, `strict: true`). |
| `npm test` (`vitest run`) | `0` | **`3` test files passed (`24 / 24` tests)** in `16.91s`: `workflows.test.tsx` (`7/7`), `app.test.tsx` (`8/8`), `ui-workflows.test.tsx` (`9/9`). |
| `npm run build` (`tsc && vite build`) | `0` | **`2113` modules** transformed and bundled into `dist/` in `12.09s`. |
| `Select-String ... 'confirm\('` | `0` | `0` remaining blocking browser `window.confirm()` calls in `frontend/src/`. |
| `docker compose config --quiet` | `125` | Blocked/failed in sandbox (`open C:\Users\Mihir\.docker\config.json: Access is denied`, Docker Desktop daemon offline). |
| `npm run test:e2e` (`playwright test`) | `BLOCKED` | Live full-stack browser suite requires running Spring Boot, PostgreSQL/pgvector, and Kafka broker unavailable offline. |

## Test Coverage Breakdown

- **`src/test/app.test.tsx` (`8` tests)**: Severity/status badge rendering, single-flight concurrent `401` refresh coalescing, `Authorization: Bearer` header SSE auth (no URL query token leak), login validation errors, refresh failure session clearing, ISO detection simulation & resolve `rootCauseStatus` payloads, `404` & unauthenticated login redirect, and `reopenedOnly=true` filter mapping.
- **`src/test/workflows.test.tsx` (`7` tests)**: No replay of non-idempotent write mutations on `401` refresh, `409` Conflict reporting without retry, credential revocation `POST` + project-scoped `read-all`, URL query escaping, `LATENCY_THRESHOLD` conditional payload fields, XSS-safe inert citation rendering (`<img src=x>`), and SSE exponential backoff + cleanup abort.
- **`src/test/ui-workflows.test.tsx` (`9` tests)**: Cross-project `403` isolation, `VIEWER` `/integrations` `403` guard, `ConfirmDialog` cancel/confirm gating, `EvidenceDrawer` XSS safety (`<script>alert(1)</script>`), `ChartContainer` `aria-expanded` table toggle, legacy `/dashboard` → `/projects/:id/overview` resolution, `DEF-FE-001` logout cleanup (`iiq_active_project` + `setup-*`), `DEF-FE-003` optional service field clearing, `DEF-FE-007` incident relationship linking (`RELATED_TO`), and `DEF-FE-006` AI governance provider saving.
