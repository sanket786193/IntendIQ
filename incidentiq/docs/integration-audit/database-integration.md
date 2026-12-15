# Database, Flyway Migrations & Transaction Consistency Verification

- **Schema Scope**: `src/main/resources/db/migration/V1` through `V11`
- **Status**: `VERIFIED_BY_INSPECTION` (All SQL schemas, repository adapters, TX boundaries, and `hibernate.ddl-auto=validate` config inspected; live PostgreSQL/pgvector execution `BLOCKED` offline).

---

## 1. Flyway Migration Inventory (`V1`–`V11`)

| Migration | Domain Scope | Key Tables Verified | Constraints & Indexes |
|---|---|---|---|
| `V1__init_auth_schema.sql` & `V2__seed_global_roles.sql` | Auth & Users | `users`, `roles`, `user_roles`, `refresh_tokens`, `auth_audit_logs` (5 tables) | Unique email, token hash index, FK cascades |
| `V3__init_project_and_service_schema.sql` | Projects, Services, Credentials, Audit | `projects`, `project_members`, `monitored_services`, `service_credentials`, `resource_audit_logs` (5 tables) | Project slug/member uniqueness, service credential prefix/hash constraints (37 constraints) |
| `V4__init_log_ingestion_schema.sql` | Structured Log Storage | `log_events` (1 table) | Composite `(project_id, event_id)` / idempotency + time-range/service indexes (12 constraints, 6 indexes) |
| `V5__init_messaging_and_outbox_schema.sql` | Outbox & Idempotent Consumers | `outbox_events`, `consumer_receipts`, `processed_log_projections` (3 tables) | Composite `(consumer_group, event_id)` PK, partial pending outbox indexes |
| `V6__init_incident_detection_schema.sql` | Detection Engine & Sliding Windows | `detection_rules`, `detection_states`, `detection_observations`, `detection_candidates`, `detection_evidence` (5 tables) | `40` constraints, `10` indexes (unique `(rule_id, group_key)`, episode deduplication) |
| `V7__init_incident_management_schema.sql` | Incident Lifecycle & Collaboration | `incidents`, `incident_response_cycles`, `incident_timeline`, `incident_comments`, `incident_evidence`, `incident_resolutions`, `incident_postmortems`, `incident_relationships`, etc. (11 tables) | `82` constraints, `13` indexes (optimistic `version`, `primary_detection_episode_id` uniqueness) |
| `V8__init_ai_analysis_schema.sql` | Durable AI RCA Jobs & Budget | `investigation_jobs`, `investigation_attempts`, `investigation_results`, `analysis_evidence`, `analysis_feedback`, `analysis_token_usage`, `project_ai_settings` (7 tables) | `48` constraints, `10` indexes (lease/token uniqueness) |
| `V9__init_rag_knowledge_base_schema.sql` | RAG Knowledge Base & pgvector | `knowledge_documents`, `knowledge_document_versions`, `knowledge_chunks` (`tsvector`), `knowledge_embeddings` (`vector`), `knowledge_indexing_jobs`, `retrieval_records`, `retrieval_citations`, etc. (10 tables) | `63` constraints, `11` indexes, pgvector extension & cosine/FTS indexing |
| `V10__init_notification_schema.sql` | Notifications, Preferences & Deliveries | `notifications`, `notification_preferences`, `project_notification_integrations`, `notification_deliveries`, `notification_delivery_attempts` (5 tables) | `30` constraints, `8` indexes (deduplication keys & delivery attempt uniqueness) |
| `V11__phase11_performance_indexes.sql` | Phase 11 Scale Tuning | — | `5` composite query optimization indexes |

---

## 2. Transaction & Concurrency Guarantees Verified in Code

- **Outbox Atomicity**: Ingestion, detection, incident transitions, AI job completion, RAG indexing, and notification scheduling insert `outbox_events` inside the **same JDBC/JPA transaction** as domain mutations (`TransactionTemplate` / `@Transactional`), preventing dual-write split brain.
- **No Network Calls Inside Database Transactions**:
  - `OutboxPublishCoordinator`: claims batch in Transaction A (`FOR UPDATE SKIP LOCKED` + `claimToken`), sends to Kafka **outside TX**, then fences `markPublished`/`scheduleRetry` by `claimToken`.
  - `InvestigationExecutionService`: splits `claimPendingBatch` (TX B), LLM provider HTTP call (non-TX), and result persistence (TX C).
  - `IndexingExecutionService` & `NotificationDeliveryExecutionService`: follow the identical Claim -> External Call -> Token-Fenced Commit pattern.
- **SQL Injection & Tenant Isolation Defense**:
  - Every `NamedParameterJdbcTemplate` / `JdbcTemplate` query uses bound parameters (`:projectId`, etc.) and enforces `project_id = :projectId` predicates (`JdbcIncidentRepositoryAdapter`, `JdbcKnowledgeRepositoryAdapter`, `JdbcDashboardQueryAdapter`). `LIKE` wildcards are escaped in incident & RAG keyword filters.
- **Verification Blocker**: Execution of Flyway `V1`–`V11` against clean `pgvector/pgvector:pg16`, unique constraint violation tests, and concurrent `SELECT FOR UPDATE` race tests require Docker Testcontainers (`12` skipped IT classes).
