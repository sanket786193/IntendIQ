# IncidentIQ Phase 13 — Initial Audit Baseline (Pre-Remediation)

> **Purpose**: Independent baseline snapshot recorded **before** any Phase 13 code modifications or remediations, challenging prior Phase 01–12 documentation claims against inspected source code, configuration, and runtime tool availability.

- **Audit Date**: 2026-12-10
- **Audited Commit (`HEAD`)**: `f7035fcf9138a26fdc7178cf731432f26321a1b7` (`Implement IncidentIQ Phases 06-11`)
- **Working Tree State at Baseline Start**: `60` uncommitted Phase 12 modified/untracked files (`git status -s`)
- **Host Environment Observed**:
  - OS: Windows
  - Java: JDK `24.0.2` (compiling with Maven `<java.version>21</java.version>` / `--release 21`)
  - Node / npm: Node `v22.16.0`, npm `11.4.1`
  - Docker Engine (`\\.\pipe\docker_engine`, `\\.\pipe\dockerDesktopLinuxEngine`): **`False` / OFFLINE** (`docker info` fails to connect to daemon)
  - `k6` CLI: Not installed on host
  - `psql` CLI: Not installed on host

---

## Initial Inspection Findings vs Prior Claims

1. **Persistence Architecture Claim Challenge**: Prior Phase 12 documentation asserted IncidentIQ uses *JdbcTemplate instead of JPA/Hibernate*. Independent inspection of `incidentiq/pom.xml` (line 40) and `@Entity` classes shows **both** are used: Spring Data JPA + Hibernate (`spring-boot-starter-data-jpa`, `ddl-auto: validate` in `prod`) in `user`, `auth`, `project`, `service`, and `audit`, plus `NamedParameterJdbcTemplate` in `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, and `dashboard`.
2. **SSE Multi-Instance Fan-Out Claim Challenge**: Prior Phase 12 docs listed *"Per-JVM SSE registry without Redis Pub/Sub fan-out"* as a missing feature. Independent inspection of `SseNotificationBrokerAdapter` (lines 57–75, 141–151) and `RedisPubSubCrossInstanceBus` shows Redis Pub/Sub SSE cross-instance fan-out (`incidentiq:v1:realtime:sse`) is **already implemented**.
3. **Unused Starters in `pom.xml`**: `pom.xml` declares `spring-boot-starter-websocket`, `spring-boot-starter-security-oauth2-client`, and `spring-ai-starter-mcp-client` (`spring.ai.mcp.client.enabled: false` in `application.yml`) with zero active application usage.
4. **CI Workflow Topology Claim Challenge**: Diagram 22 in `docs/architecture/system-diagrams.md` stated `.github/workflows/ci.yml` spawns GHA `services:` containers (`PG+pgvector, Kafka, Redis`); reading `.github/workflows/ci.yml` shows it runs `./mvnw clean verify -B` directly (relying on Testcontainers on `ubuntu-latest` Docker socket).
5. **Discovered Functional & Security Bugs at Baseline**:
   - `DEF-P13-001` (**P1**): `JdbcKnowledgeRepositoryAdapter.keywordSearch()` (`ILIKE :likeTerm`) does not escape `\`, `%`, `_` or specify `ESCAPE '\'`.
   - `DEF-P13-002` (**P1**): `IncidentsListPage.tsx` filter dropdown offers `<option value="REOPENED">REOPENED</option>`, sending `?status=REOPENED` which fails backend validation with HTTP 400 (`IncidentStatus` only permits `OPEN`, `ACKNOWLEDGED`, `INVESTIGATING`, `MITIGATED`, `RESOLVED`, `MERGED`; backend uses `reopenedOnly=true`).
   - `DEF-P13-003` (**P1**): `JdbcLogSearchAdapter` returns `serviceName = null` in both search summary and log detail queries, and `LogExplorerPage.tsx` renders `{l.serviceName}` with no fallback, leaving the `Service` column blank.
   - `DEF-P13-004` (**P1**): `DetectionRulesPage.tsx` swallows `initMut` and `simMut` errors with no `onError` handler or error alert.
   - `DEF-P13-005` (**P1**): `frontend/package.json` defines `"test:e2e": "playwright test"`, while `@playwright/test` and `playwright.config.ts` do not exist.
   - `DEF-P13-006` (**P1**): `npm audit` flags `zod < 4.6.6` high runtime advisory + dev-only `tinypool` critical advisories (`ci.yml` gates runtime only on `--audit-level=critical`).
   - `DEF-P13-008` (**P2**): `ProviderResilienceGuard` / `EmbeddingResilienceGuard` executors lack explicit shutdown lifecycle hooks; disabled user JWTs remain valid for their short `15m` access TTL because `AdminUserController` has read-only `GET /admin/users` only.
6. **Hard Runtime Blocker**: With Docker Desktop daemon offline, all `11` Testcontainers `*IntegrationTest` suites, `IncidentIqApplicationTests`, Flyway PostgreSQL execution, Kafka broker verification, Redis container verification, `pgvector` SQL verification, `k6`, Docker image builds, Compose startup, `pg_dump` restore verification, Playwright browser E2E, and UI screenshot capture are **`BLOCKED`** on this host.
