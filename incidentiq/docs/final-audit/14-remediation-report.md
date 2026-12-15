# Phase 13 — Defect Remediation & Regression Test Report

- **Remediation Date**: 2026-12-10
- **Scope**: Minimal, targeted fixes for feasible P1/P2 defects discovered independently in Phase 13 without expanding scope or breaking existing functionality.

---

## Remediations Implemented

| Defect ID | Summary of Code / Doc Fix | Modified / Added Files | Regression Coverage |
|---|---|---|---|
| **`DEF-P13-001`** (`P1`) | Escaped `\`, `%`, `_` via `escapeLike(...)` and added `ESCAPE '\'` on `c.content ILIKE :likeTerm` and `d.title ILIKE :likeTerm` inside `JdbcKnowledgeRepositoryAdapter.keywordSearch()`. | [JdbcKnowledgeRepositoryAdapter.java](file:///c:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java) | [RagKeywordEscapingTest.java](file:///c:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/rag/RagKeywordEscapingTest.java) |
| **`DEF-P13-002`** (`P1`) | Replaced invalid `<option value="REOPENED">` (which threw HTTP 400 in backend `IncidentStatus`) with valid `MERGED` and `REOPENED_ONLY` mapped to `reopenedOnly=true` in `IncidentsListPage.tsx`; removed dead `'REOPENED'` array entries in `IncidentDetailPage.tsx`. | [IncidentsListPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/IncidentsListPage.tsx), [IncidentDetailPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/IncidentDetailPage.tsx) | [app.test.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/test/app.test.tsx) (`8/8` Vitest passing) |
| **`DEF-P13-003`** (`P1`) | Joined `LEFT JOIN monitored_services s ON s.id = l.service_id` (`s.name AS service_name`) in `JdbcLogSearchAdapter.search()` and `findByIdAndProjectId()`, and added client fallback lookup (`l.serviceName \|\| serviceNameMap.get(l.serviceId) \|\| l.serviceId`) in `LogExplorerPage.tsx`. | [JdbcLogSearchAdapter.java](file:///c:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java), [LogExplorerPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/LogExplorerPage.tsx) | [JdbcLogSearchAdapterServiceNameTest.java](file:///c:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/ingestion/JdbcLogSearchAdapterServiceNameTest.java) |
| **`DEF-P13-004`** (`P1`) | Added `mutError` state, `onError` callbacks on `initMut`/`simMut`, and visible `<ErrorPanel>` banner in `DetectionRulesPage.tsx`. | [DetectionRulesPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/DetectionRulesPage.tsx) | Verified via TypeScript check & Vite build |
| **`DEF-P13-007`** (`P2`) | Corrected documentation drift across `README.md`, `system-diagrams.md`, `interview-preparation.md`, and `project-explanation.md` (hybrid JPA + `JdbcTemplate`, implemented Redis Pub/Sub SSE fan-out via `RedisPubSubCrossInstanceBus`, `ci.yml` Testcontainers execution), and documented unused `pom.xml` starters honestly. | [README.md](file:///c:/Second-Project/incidentiq/incidentiq/README.md), [system-diagrams.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/architecture/system-diagrams.md), [interview-preparation.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/portfolio/interview-preparation.md), [project-explanation.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/portfolio/project-explanation.md) | Audited directly against `pom.xml`, `ci.yml`, `RedisPubSubCrossInstanceBus.java` |

## Intentionally Deferred Items (With Blockers)
- **`DEF-P13-005` (`npm run test:e2e`)**: Deferred because `@playwright/test` and Playwright browsers are not installed offline.
- **`DEF-P13-006` (`zod < 4.6.6` high advisory & CI gate)**: Deferred because upgrading `zod` across major v3->v4 requires dependency compatibility testing against `@hookform/resolvers`.
- **`DEF-P13-008` (Executor `@PreDestroy` & Stateless Disabled JWT Window)**: Non-blocking P2 items documented cleanly (`ProviderResilienceGuard`/`EmbeddingResilienceGuard` use daemon pools; active JWTs expire after 15m TTL).
