# Log Storage Database Schema (Flyway V4)

Defined in [V4__init_log_ingestion_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V4__init_log_ingestion_schema.sql).

## 1. Parent Table Constraint

`monitored_services` gains:
- `CONSTRAINT uq_monitored_services_project_id_id UNIQUE (project_id, id)`

This enables a composite foreign key on `log_events` guaranteeing a persisted log event's `service_id` can never point to a service in another project.

## 2. `log_events` Columns

| Column | Type | Nullable | Notes |
|---|---|---|---|
| `id` | `UUID` | No | Primary key generated at ingestion |
| `event_id` | `VARCHAR(128)` | No | Client-supplied idempotency key per service |
| `project_id` | `UUID` | No | Server-derived from `ServicePrincipal` |
| `service_id` | `UUID` | No | Server-derived from `ServicePrincipal` |
| `environment` | `VARCHAR(30)` | No | Check constraint: `DEVELOPMENT`, `STAGING`, `PRODUCTION` |
| `level` | `VARCHAR(10)` | No | Check constraint: `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR`, `FATAL` |
| `message` | `TEXT` | No | Sanitized log message |
| `logger_name` | `VARCHAR(255)` | Yes | Optional trimmed logger name |
| `thread_name` | `VARCHAR(255)` | Yes | Optional trimmed thread name |
| `trace_id` | `VARCHAR(32)` | Yes | Lowercase 32-char hex W3C Trace ID |
| `span_id` | `VARCHAR(16)` | Yes | Lowercase 16-char hex W3C Span ID |
| `correlation_id` | `VARCHAR(128)` | Yes | Application correlation identifier |
| `exception_type` | `VARCHAR(255)` | Yes | Fully-qualified exception class name |
| `stack_trace` | `TEXT` | Yes | Sanitized exception stack trace |
| `attributes` | `JSONB` | No | Default `'{}'::jsonb`; recursively sanitized map |
| `service_version` | `VARCHAR(100)` | Yes | Optional caller version string |
| `content_fingerprint` | `VARCHAR(64)` | No | Lowercase hex SHA-256 over canonical sanitized fields |
| `occurred_at` | `TIMESTAMPTZ` | No | Event timestamp in UTC |
| `ingested_at` | `TIMESTAMPTZ` | No | Server ingestion timestamp in UTC |

## 3. Constraints & Indexes

- **Constraints**:
  - `uq_log_service_event UNIQUE (service_id, event_id)`
  - `chk_log_events_level`, `chk_log_events_environment`
  - `fk_log_events_project` (`ON DELETE CASCADE`)
  - `fk_log_events_service` (`(project_id, service_id) REFERENCES monitored_services (project_id, id) ON DELETE CASCADE`)
- **Indexes** (6 total; avoids duplicating `(service_id, event_id)` already backed by `uq_log_service_event`):
  - `idx_log_events_project_occurred_id (project_id, occurred_at DESC, id DESC)`
  - `idx_log_events_service_occurred_id (service_id, occurred_at DESC, id DESC)`
  - `idx_log_events_project_level_occurred (project_id, level, occurred_at DESC)`
  - `idx_log_events_project_trace_occurred (project_id, trace_id, occurred_at DESC)`
  - `idx_log_events_project_corr_occurred (project_id, correlation_id, occurred_at DESC)`
  - `idx_log_events_ingested_at (ingested_at)`
