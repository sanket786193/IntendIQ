# ADR: Log Storage Strategy (PostgreSQL + Spring JDBC)

## Status
Accepted (Phase 04)

## Context
IncidentIQ needs a high-throughput, transactional structured log store in Phase 04 without prematurely operating an external search cluster (OpenSearch/Elasticsearch) or introducing JPA entity lifecycle overhead on write-heavy append workloads.

## Decision
1. Store structured log events in PostgreSQL `log_events` managed by Flyway (`V4__init_log_ingestion_schema.sql`), using `JSONB` for flexible event `attributes` and a composite foreign key `(project_id, service_id) REFERENCES monitored_services (project_id, id)` to enforce tenant hierarchy integrity at the database level.
2. Bypass Hibernate/JPA on the `ingestion` write and search paths in favor of parameterized `NamedParameterJdbcTemplate` batch SQL (`INSERT ... ON CONFLICT`) and native keyset pagination queries.
3. Implement bounded-batch scheduled retention cleanup (`LogRetentionService`) indexed on `ingested_at` (`idx_log_events_ingested_at`).

## Consequences
- Avoids ORM entity caching, dirty checking, and N+1 traps on ingestion bursts.
- Keeps operational footprint single-database (`PostgreSQL`) until scale justifies time partitioning or dedicated analytical storage.
- Keyset pagination (`occurred_at DESC, id DESC`) prevents `OFFSET` scan degradation on deep history pages.
