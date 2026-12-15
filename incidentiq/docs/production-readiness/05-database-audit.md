# 05 — Database & Transaction Audit

- **Audit Date**: 2026-12-10
- **Live DB Status**: **`BLOCKED`** locally (`dockerDesktopLinuxEngine` offline, `psql` absent).

---

## Findings & Verification Summary

- **Schema & Migrations (`V1`–`V11`)**: All 11 Flyway SQL migrations are forward-only (`ddl-auto: validate` in `prod`), define foreign keys, unique constraints (`consumer_receipts`, `log_events` deduplication, `refresh_tokens` hashes), optimistic concurrency `version` columns (`incidents`, `detection_rules`, `investigation_jobs`, `notification_deliveries`), `pgvector` extension + embeddings + GIN `tsvector` (`V9`), and partial/composite indexes (`V11`).
- **Transaction Boundaries**:
  - Long-running external calls (Kafka publishing, OpenAI/Ollama chat, embeddings, SMTP/Webhook HTTP) execute outside PostgreSQL transactions; short `TransactionTemplate` blocks claim/recover/commit worker state (`OutboxPublishCoordinator`, `InvestigationExecutionService`, `IndexingExecutionService`, `NotificationDeliveryExecutionService`), preventing HikariCP starvation.
  - Refresh reuse detection uses `noRollbackFor` + `FOR UPDATE` row lock (`RefreshTokenService`) so family revocation commits reliably on reuse exception.
- **SQL Fixes Applied**:
  - `JdbcKnowledgeRepositoryAdapter.keywordSearch()` escaped `\`, `%`, `_` with `ESCAPE '\'` (`DEF-P13-001`, verified via `RagKeywordEscapingTest`).
  - `JdbcLogSearchAdapter.search()` and `findByIdAndProjectId()` joined `LEFT JOIN monitored_services s ON s.id = l.service_id` to return `s.name AS service_name` (`DEF-P13-003`, verified via `JdbcLogSearchAdapterServiceNameTest`).
- **Blocked Verifications**: Live Flyway init/upgrade, PostgreSQL `EXPLAIN ANALYZE`, concurrent optimistic-lock `409` races, `FOR UPDATE SKIP LOCKED` multi-worker tests, and isolated `pg_dump`/restore tests remain **`BLOCKED`** without Docker.
