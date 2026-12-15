# 12 — Remediation & Verification Report

- **Date**: 2026-12-10
- **Scope**: Minimal, targeted fixes verified with automated unit/slice/frontend suites.

---

## Fixes Verified in Latest Clean Run

1. **Executor Lifecycle Cleanup (`ProviderResilienceGuard`, `EmbeddingResilienceGuard`)**:
   - Implemented `org.springframework.beans.factory.DisposableBean` (`destroy()` invoking `shutdownNow()`) on both bulkhead executor pools (`incidentiq-llm-call`, `incidentiq-embedding-call`).
   - Verified via [ResilienceExecutorShutdownTest.java](file:///c:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/reliability/ResilienceExecutorShutdownTest.java) (`1/1` passing inside `176/176` Surefire run).
2. **RAG Keyword Search Wildcard Escaping (`DEF-P13-001`)**:
   - Added `escapeLike()` (`\`, `%`, `_`) and SQL `ESCAPE '\'` in [JdbcKnowledgeRepositoryAdapter.java](file:///c:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java).
   - Verified via [RagKeywordEscapingTest.java](file:///c:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/rag/RagKeywordEscapingTest.java) (`1/1` passing).
3. **Log Explorer Service Name & UI Fallback (`DEF-P13-003`)**:
   - Joined `LEFT JOIN monitored_services s ON s.id = l.service_id` (`s.name AS service_name`) in [JdbcLogSearchAdapter.java](file:///c:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java) and added `serviceNameMap` fallback in [LogExplorerPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/LogExplorerPage.tsx).
   - Verified via [JdbcLogSearchAdapterServiceNameTest.java](file:///c:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/ingestion/JdbcLogSearchAdapterServiceNameTest.java) (`1/1` passing) and `npm run build`.
4. **Incidents Reopened Filter & Cross-Project UI State Resets (`DEF-P13-002`, `DEF-P13-004`, `DEF-P13-008`)**:
   - Fixed `?status=REOPENED` HTTP-400 filter bug in [IncidentsListPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/IncidentsListPage.tsx), added error banner to [DetectionRulesPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/pages/DetectionRulesPage.tsx), and cleared project-scoped local component state (`selectedLogId`, `selectedServiceId`, `issuedKey`, `simResult`, errors) on `activeProjectId` switches across `LogExplorerPage.tsx`, `DetectionRulesPage.tsx`, and `ServicesAndCredentialsPage.tsx`.
   - Verified via `npm run lint`, `npm test` (`8/8` passing), and `npm run build`.
5. **Documentation Alignment (`DEF-P13-007`)**:
   - Aligned docs cleanly with actual `spring-boot-starter-data-jpa` + `JdbcTemplate` hybrid, `RedisPubSubCrossInstanceBus` SSE fan-out, and `.github/workflows/ci.yml` Testcontainers runner model.
