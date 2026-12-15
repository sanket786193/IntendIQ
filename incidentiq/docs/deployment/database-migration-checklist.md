# IncidentIQ Database Migration Safety Checklist

- **Migration Engine**: Flyway (`spring.flyway.enabled=true`, `locations=classpath:db/migration`)
- **Hibernate Setting**: `spring.jpa.hibernate.ddl-auto=validate` in all profiles (`application.yml`, `application-prod.yml`, `application-test.yml`). Never set `update` or `create-drop` in production.

---

## 1. Verified Migration Inventory (`V1`–`V11`)

| Version | File | Purpose |
|---|---|---|
| `V1` | `V1__init_auth_schema.sql` | `users`, `roles`, `user_roles`, `refresh_tokens`, `auth_audit_logs` |
| `V2` | `V2__seed_global_roles.sql` | Seed `USER`, `ADMIN` roles |
| `V3` | `V3__init_project_and_service_schema.sql` | `projects`, `project_members`, `monitored_services`, `service_credentials`, `resource_audit_logs` |
| `V4` | `V4__init_log_ingestion_schema.sql` | `log_events` + keyset/search indexes |
| `V5` | `V5__init_messaging_and_outbox_schema.sql` | `outbox_events`, `consumer_receipts`, `processed_log_projections` |
| `V6` | `V6__init_incident_detection_schema.sql` | `detection_rules`, `detection_windows`, `detection_candidates`, `detection_episodes` |
| `V7` | `V7__init_incident_management_schema.sql` | `incidents`, `incident_timeline_entries`, `incident_comments`, `incident_evidence`, `incident_postmortems` |
| `V8` | `V8__init_ai_analysis_schema.sql` | `project_ai_settings`, `investigation_jobs`, `investigation_attempts`, `investigation_results`, `analysis_feedback` |
| `V9` | `V9__init_rag_knowledge_base_schema.sql` | `CREATE EXTENSION vector`, `knowledge_documents`, `knowledge_document_versions`, `knowledge_chunks` (`TSVECTOR`), `knowledge_embeddings` (`VECTOR`), `knowledge_indexing_jobs` |
| `V10` | `V10__init_notification_schema.sql` | `notifications`, `notification_preferences`, `project_notification_integrations`, `notification_deliveries`, `notification_delivery_attempts` |
| `V11` | `V11__phase11_performance_indexes.sql` | Composite & partial indexes on `log_events`, `incidents`, `notifications` |

---

## 2. Pre-Deployment & Upgrade Rules

1. **Never edit applied migrations**: Once a `V*.sql` file has been applied to any environment, treat it as immutable; create a new `V{N+1}__*.sql` migration for any schema evolution.
2. **Pre-migration backup**: Always run `./scripts/backup/backup-postgres.sh` before deploying a release containing new Flyway migrations (`deploy.sh` automates this when the Postgres container is running).
3. **pgvector prerequisite**: Target PostgreSQL 16 must have the `pgvector` extension package installed (`pgvector/pgvector:pg16` image).
4. **Multi-instance coordination**: Flyway automatically acquires a PostgreSQL advisory/table lock on `flyway_schema_history` so starting `app-1` and `app-2` concurrently serializes migrations safely.
5. **Backward-compatible (Expand/Contract) pattern**: Add nullable columns or new indexes (`CREATE INDEX IF NOT EXISTS`) first; defer dropping old columns until the previous application version is retired.
6. **Failure recovery**: If a migration fails mid-way, inspect `flyway_schema_history`, restore from the pre-deploy `pg_dump` backup (`scripts/backup/restore-postgres.sh`), and never mark a broken migration successful via `flyway repair` without verifying schema state.
7. **Verification Status**: Migrations `V1`–`V11` were inspected statically; live empty-DB and sequential execution (`*IntegrationTest`) are `BLOCKED` locally until Docker Desktop is running.
