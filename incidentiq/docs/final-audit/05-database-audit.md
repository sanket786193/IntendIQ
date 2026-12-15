# Phase 13 — Database & Transaction Correctness Audit

- **Audit Date**: 2026-12-10
- **Live PostgreSQL Execution Status**: **`BLOCKED`** locally because Docker Desktop (`//./pipe/dockerDesktopLinuxEngine`) is offline (`psql` also unavailable). All runtime SQL, Flyway, locking concurrency, and `pgvector` claims below distinguish **static/mock-verified** vs **live DB unverified (`BLOCKED`)**.

---

## 1. Schema, Migrations & Constraints (`V1`–`V11`)

- **Flyway Ordering**: Strictly sequential `V1__init_auth_schema.sql` through `V11__phase11_performance_indexes.sql`, forward-only, paired with `spring.jpa.hibernate.ddl-auto: validate` in `application-prod.yml`.
- **Vector Extension & Dimensions**: `V9__init_rag_knowledge_base_schema.sql` executes `CREATE EXTENSION IF NOT EXISTS vector;` and creates `knowledge_embeddings` + `knowledge_embedding_cache` + GIN FTS `tsvector` index (`idx_knowledge_chunks_fts`). Dimension checks enforce matching embedding model dimensions before persistence.
- **Uniqueness & Referential Integrity Inspected**:
  - `log_events`: deduplication unique constraints on service + `event_id` (`ON CONFLICT DO NOTHING`).
  - `consumer_receipts`: unique constraint on `(consumer_group, event_id)` guaranteeing idempotent consumer commits.
  - `incidents`: optimistic concurrency `version` column checked on every lifecycle/resolution update (`409 Conflict`), plus reference counters (`incident_reference_counters`) and `incident_detection_links`.
  - `investigation_jobs` / `knowledge_indexing_jobs` / `notification_deliveries` / `outbox_events`: lease columns (`claimed_by`, `claim_token`, `claimed_until`), attempt counters, and version/fencing checks.

---

## 2. Critical Transactional Invariants Assessment

| Invariant | Design & Code Mechanism Inspected | Independent Verification Status |
|---|---|---|
| **1. Acknowledged ingestion corresponds to durable records** | `LogIngestionService` (`@Transactional`) persists `log_events` and `outbox_events` in one TX prior to HTTP `202`. | **Unit/Service Verified** (`LogIngestionAndQueryServiceTest`); **Live DB `BLOCKED`** (`LogIngestionPostgresIntegrationTest`). |
| **2. Committed business event has recoverable outbox record** | All async domain modules (`ingestion`, `detection`, `incident`, `analysis`, `rag`, `notification`) enqueue `outbox_events` in the caller transaction; `OutboxPublishCoordinator` claims via `FOR UPDATE SKIP LOCKED` and recovers expired claims inside `TransactionTemplate`. | **Unit Verified** (`OutboxPublisherAndEventProcessingTest`); **Live Kafka/DB `BLOCKED`**. |
| **3. Duplicate Kafka delivery produces no duplicate effects** | `EventProcessingService` (`@Transactional`) inserts `ConsumerReceipt` first and returns `DUPLICATE` on conflict before running handlers. | **Unit Verified** (`OutboxPublisherAndEventProcessingTest`); **Live Kafka/DB `BLOCKED`**. |
| **4. Detection episode does not spawn duplicate incidents** | `DetectionCandidate` episode deduplication + `AutomaticIncidentCreationService` unique link / upsert guards. | **Unit Verified** (`IncidentUseCasesAndCollaborationTest`); **Live Concurrency `BLOCKED`**. |
| **5. Logical AI job does not create duplicate completed analyses** | `investigation_jobs` lease token fencing (`claimNextBatch`, fenced completion update, unique auto-trigger `(incident_id, kafka_event_id, revision)`), plus Phase 12 fix wrapping `recoverExpiredLeases()` inside `TransactionTemplate`. | **Unit Verified** (`AnalysisUseCasesAndEvaluationTest`); **Live DB Concurrency `BLOCKED`**. |
| **6. Deleted knowledge excluded from retrieval & citations** | `JdbcKnowledgeRepositoryAdapter` enforces `AND d.deleted_at IS NULL AND d.active_version_id = c.document_version_id` and `c.project_id = :projectId` on both `semanticSearch` and `keywordSearch`. | **Unit Verified** (`RagUseCasesAndEvaluationTest`, `RagKeywordEscapingTest`); **Live pgvector `BLOCKED`**. |
| **7. Concurrent incident transitions cannot silently overwrite** | `IncidentLifecycleService` passes `expectedVersion` down to `JdbcIncidentRepositoryAdapter` (`WHERE id = ? AND version = ?`), throwing optimistic conflict (`409`). | **Unit Verified** (`IncidentUseCasesAndCollaborationTest`, `IncidentWebSecuritySliceTest`); **Live DB `BLOCKED`**. |

---

## 3. SQL Security & Escaping Audit

- `JdbcIncidentRepositoryAdapter.java:356`, `JdbcLogSearchAdapter.java:91,350`, `SpringDataProjectRepository.java:30,46`, and `ServicePersistenceAdapter.java:136` all escape `\`, `%`, `_` cleanly.
- **Defect Caught & Remediated (`DEF-P13-001`)**: `JdbcKnowledgeRepositoryAdapter.keywordSearch()` previously interpolated raw `:likeTerm` into `c.content ILIKE :likeTerm` and `d.title ILIKE :likeTerm` without escaping `%`/`_`/`\` or specifying `ESCAPE '\'`. Patched cleanly in Phase 13 and covered by `RagKeywordEscapingTest`.
- **Service Name Missing in Log Search (`DEF-P13-003`)**: `JdbcLogSearchAdapter` now joins `LEFT JOIN monitored_services s ON s.id = l.service_id` for `s.name AS service_name`, covered by `JdbcLogSearchAdapterServiceNameTest`.
