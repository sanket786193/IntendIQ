# IncidentIQ Development Status

- **Current Phase**: Phase F5 — Release Candidate `v1.0.0-rc1` (Landing Page, Isolated Demo, Docs Portal & Portfolio)
- **Branch**: `Incident-Lifecycle-Management`
- **Last Updated**: 2026-12-15

---

## 1. Status Legend

- `VERIFIED_COMPLETE` — Implemented and verified via automated execution in this environment.
- `IMPLEMENTED_UNVERIFIED` — Implemented and compiled cleanly, but runtime execution requires external infrastructure unavailable here (Docker / PostgreSQL / `pgvector` / Kafka / Redis / Mailpit / live browser target / paid LLM keys).
- `PARTIALLY_IMPLEMENTED` — Core contracts exist; minor optional scope deferred or incomplete.
- `NOT_IMPLEMENTED` — Not implemented.
- `BLOCKED` — Blocked by an environment dependency (Docker Desktop daemon offline on this Windows host).

---

## 2. Phase 01–12 Capability Matrix

| Capability | Status | Evidence / Notes |
|---|---|---|
| Phase 01–11: Hexagonal & Modular Monolith Boundaries (`ArchitectureFitnessTest`) | `VERIFIED_COMPLETE` | ArchUnit `35/35` rules passing (`0` violations, zero cycles across 13 feature + cross-cutting packages). |
| Phase 02: Auth, Argon2id (`DelegatingPasswordEncoder`), RS256 JWT, Refresh Rotation, RBAC & Auth Rate Limiting | `VERIFIED_COMPLETE` | `LoginServiceTest`, `RefreshTokenServiceTest`, `WebSecuritySliceTest` (`6/6`), `JwtTokenAndAuthorizationTest` (`3/3`), `InMemoryAuthRateLimiterTest`. |
| Phase 03: `Project`, `ProjectMember`, `MonitoredService`, `ServiceCredential` (HMAC-SHA256), Audit | `VERIFIED_COMPLETE` | `ProjectDomainAndAuthorizationTest`, `ProjectLifecycleAndMembershipServiceTest`, `ProjectAndServiceWebSecurityTest`, `ServiceLifecycleAndCredentialTest` (`3/3`), `ResourceAuditServiceTest` (`1/1`), `UserManagementServiceTest` (`1/1`). |
| Phase 04: Log Ingestion Auth (`X-IncidentIQ-API-Key`), Validation, Normalization, Sanitization, Query & Retention | `VERIFIED_COMPLETE` | `LogValidationNormalizationSanitizationTest`, `LogIngestionAndQueryServiceTest`, `IngestionWebSecuritySliceTest`. |
| Phase 05: Event Envelope, Jackson Codec, Transactional Outbox (`FOR UPDATE SKIP LOCKED`), Idempotent Consumer, Replay & Admin RBAC | `VERIFIED_COMPLETE` | `MessagingDomainAndCodecTest`, `OutboxPublisherAndEventProcessingTest`, `AdminReplayWebSecuritySliceTest`. |
| Phase 06: Detection Rules (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`), Sliding Window, Fingerprinting, Recovery & Simulation | `VERIFIED_COMPLETE` | `DetectionAlgorithmAndFingerprintTest`, `DetectionPipelineRecoveryAndSimulationTest`, `DetectionWebSecuritySliceTest`. |
| Phase 07: `Incident` State Machine (`IncidentTransitionPolicy`), Idempotency, Optimistic Locking (`409`), Timeline, Comments, Evidence, Merge & Postmortems | `VERIFIED_COMPLETE` | `IncidentDomainAndStateMachineTest`, `IncidentUseCasesAndCollaborationTest`, `IncidentWebSecuritySliceTest`. Fixed SQL `LIKE` wildcard escaping in `JdbcIncidentRepositoryAdapter`. |
| Phase 08: AI Root Cause Analysis (`investigation_jobs`, `ContextSanitizer`, `TokenBudgetManager`, 9-stage `AiResponseValidator`, bounded `IncidentInvestigationTools`) | `VERIFIED_COMPLETE` (Deterministic) / `IMPLEMENTED_UNVERIFIED` (Live OpenAI/Ollama) | `AnalysisDomainAndValidationTest`, `AnalysisUseCasesAndEvaluationTest` (`20` eval scenarios), `IncidentInvestigationToolsTest` (`1/1`), `AnalysisWebSecuritySliceTest`. Fixed P0 lease-recovery TX boundary in `InvestigationExecutionService`. |
| Phase 09: RAG (`HeadingAwareChunker`, safe parsers, embedding cache, pgvector + `tsvector` RRF hybrid search, 20 eval scenarios) | `VERIFIED_COMPLETE` (Unit/Eval) / `IMPLEMENTED_UNVERIFIED` (Live pgvector/Ollama/OpenAI) | `RagDomainChunkingAndRankingTest`, `RagUseCasesAndEvaluationTest`, `RagWebSecuritySliceTest`. Fixed P0 lease-recovery TX boundary in `IndexingExecutionService`. |
| Phase 10: Notification Routing, Quiet Hours, AES-256-GCM Integration Secrets, SSRF Guard, HMAC Webhooks, SMTP & SSE | `VERIFIED_COMPLETE` (Unit/Slice) / `IMPLEMENTED_UNVERIFIED` (Live Mailpit/Slack) | `NotificationDomainAndRoutingTest`, `NotificationAndDashboardWebSecuritySliceTest`, `DashboardAggregationServiceTest`. Fixed P0 missing-secret prod fallback in `AesSecretCipherAdapter` & `SecureServiceCredentialCryptoAdapter`. |
| Phase 11: Redis Cache-Aside, Lua Token-Bucket Rate Limiter, Backpressure, Observability & SLO Metrics | `VERIFIED_COMPLETE` (Unit/Slice) / `BLOCKED` (Live Redis/Prometheus/k6) | `ReliabilityCacheAndRateLimitTest`, `ReliabilityWebSecuritySliceTest` (`2/2`), `ResilienceCircuitBreakerBackpressureTest`, `MonitoringLoggingAndSloTest` (`3/3`). Fixed P1 `/analyses` & `/events/stream` route matching in `ApiRateLimitAndBackpressureFilter`. |
| Phase 12: Frontend TypeScript, Vitest, Production Vite Build & DTO Fixes | `VERIFIED_COMPLETE` (Build/Unit) / `BLOCKED` (Playwright E2E) | Fixed DTO alignment (`ServiceCredential`, `AnalysisEvidence`, `simulateRule`, `resolve`), member role/remove UI, `NotFoundPage`, Vite manualChunks. `npm run lint`, `npm test` (`7/7`), `npm run build` pass. |
| Phase 12: Fail-Fast Production Config, Docker Images, `compose.prod.yml`, Nginx TLS/SSE, CI/CD Workflows & Backup/Demo Scripts | `VERIFIED_COMPLETE` (Config/Unit) / `BLOCKED` (Live Docker Execution) | `ProductionConfigurationValidatorTest` (`1/1`), `Dockerfile`, `frontend/Dockerfile`, `compose.prod.yml`, `infra/nginx/*`, `.github/workflows/{ci,release}.yml`, `scripts/{backup,deployment,demo}/*`. |
| Phase 12: OpenAPI 3.1 Export, Postman Collection, 24 Mermaid Diagrams, Security Audits, Portfolio Docs & Final Scorecard | `VERIFIED_COMPLETE` | `OpenApiSpecExportTest` (`1/1`) exported `docs/api/openapi.json` (`10,278` lines); Postman collection, `system-diagrams.md`, `docs/security/*`, `docs/portfolio/*`, `README.md`, `FINAL-PROJECT-REPORT.md`. |
| Phase 13+: Independent Audit, Production-Readiness Fixes (`DEF-P13-001`..`004`, `007`, `008` executor shutdown + project-switch UI resets) & `docs/production-readiness/` (`01`–`15`) | `VERIFIED_COMPLETE` (Unit/Slice/Docs) / `BLOCKED` (Docker ITs/k6/Live AI) | Fixed RAG `ILIKE` wildcard escaping (`RagKeywordEscapingTest`), `IncidentsListPage` `REOPENED_ONLY` filter, `JdbcLogSearchAdapter` `LEFT JOIN monitored_services` (`JdbcLogSearchAdapterServiceNameTest`), `DetectionRulesPage` error alerts, `DisposableBean` executor shutdown (`ResilienceExecutorShutdownTest`), project-switch UI state clears, and doc drift (`RedisPubSubCrossInstanceBus` + JPA/JdbcTemplate). |
| Full-Stack Integration Audit (`DEF-INT-001`..`006` fixes & `docs/integration-audit/`) | `VERIFIED_COMPLETE` (Unit/Slice/FE) / `BLOCKED` (Live Containers/Playwright/k6) | Fixed ingestion CORS preflight (`SecurityConfig`), `10MB` multipart limit + `413` handler (`application.yml`, `GlobalExceptionHandler`), RFC 9457 `errors` parsing (`apiClient.ts`), `IngestLogResponse` typing, `LogExplorerPage` URL persistence (`correlationId`/`keyword`), and delivery retry error state. |
| Phase F5: Landing Page (`/`), Brand/SEO, Docs Portal (`/docs/*`), Isolated Demo Sandbox (`/demo` + `com.incidentiq.demo`), Batch Script/k6 Fixes & Portfolio (`v1.0.0-rc1`) | `VERIFIED_COMPLETE` (Unit/Slice/FE) / `BLOCKED` (Live Containers/Playwright/k6) | Added `LandingPage`, `DocsPortalPage` (5-language SDK examples), `DemoWorkspacePage` + `com.incidentiq.demo` (`DemoWorkspaceServiceTest`, `DemoWebSecuritySliceTest`), real screenshots (`docs/assets/screenshots/*.png`), fixed `"events"` -> `"logs"` batch scripts & `k6` assertions, and wrote `docs/release/*` & `docs/portfolio/case-study.md`. |
| Testcontainers Suites (`11` `*IntegrationTest` + `1` `IncidentIqApplicationTests`), Live Compose, `pg_dump` Restore, `k6`, Live Playwright | `BLOCKED` | Blocked by inactive Docker Desktop daemon offline on Windows host. |

---

## 3. Command & Verification Log (Latest `1.0.0-rc1` Verification Run)

| Check | Command | Outcome | Notes |
|---|---|---|---|
| Backend Clean Verify (Unit, Slice, Security, ArchUnit, JaCoCo, Repackage) | `Set-Location incidentiq; $env:JAVA_HOME = "C:\Program Files\Java\jdk-24"; .\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"` | **PASS** (`BUILD SUCCESS`, `01:36 min`) | `1,058` main & `66` test Java files compiled (`--release 21`). Surefire: **`182 / 182` passed** (`0` failures/errors/skipped, incl. `35` ArchUnit checks, demo isolation/quota tests, and CORS/`413` regression tests). Failsafe: `12` IT classes skipped via `-DskipITs`. Repackaged `target/incidentiq-1.0.0-rc1.jar`. |
| JaCoCo Code Coverage Extraction | Parsed `incidentiq\target\site\jacoco\jacoco.csv` (`981` classes analyzed) | **MEASURED** | Overall (unit/slice only): `49.74%` instruction (`54,320/109,199`), `50.07%` line (`10,886/21,742`), `36.21%` branch (`2,648/7,313`). Infrastructure persistence ITs excluded via `-DskipITs`. |
| Frontend Typecheck, Vitest & Production Build | `Set-Location incidentiq\frontend; npm run typecheck; npm test; npm run build` | **PASS** | `tsc --noEmit -p tsconfig.app.json` (`0` errors) + `vite build` (`2,122` modules bundled in `7.61s`, entry JS `68.49 kB` / `18.53 kB` gzip, CSS `33.15 kB`, lazy `LandingPage` `20.26 kB`, `DocsPortalPage` `21.64 kB`, `DemoWorkspacePage` `33.78 kB`); Vitest: **`30 / 30` passed** across `4` files (`workflows.test.tsx` `8/8`, `app.test.tsx` `8/8`, `f5-release.test.tsx` `4/4`, `ui-workflows.test.tsx` `10/10`). |
| Docker Daemon / `k6` / `psql` Availability | Offline check (`Get-Command psql`, `Get-Command k6`, Docker pipe) | `BLOCKED` | Docker daemon offline; `k6` & `psql` absent; Testcontainers ITs, Compose boot, live Postgres/Kafka/Redis/k6/Playwright runtime execution remain blocked until Docker runs. |
