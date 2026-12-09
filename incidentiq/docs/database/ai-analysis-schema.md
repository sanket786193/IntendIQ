# Phase 08 — AI Analysis Database Schema (`V8__init_ai_analysis_schema.sql`)

Migration: [V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql)

## Entity Relationship Diagram

```mermaid
erDiagram
    PROJECTS ||--o| PROJECT_AI_SETTINGS : "configures"
    INCIDENTS ||--o{ INVESTIGATION_JOBS : "triggers"
    INVESTIGATION_JOBS ||--o{ INVESTIGATION_ATTEMPTS : "executes"
    INVESTIGATION_JOBS ||--o| INCIDENT_ANALYSES : "produces"
    INVESTIGATION_JOBS ||--o{ ANALYSIS_EVIDENCE : "snapshots"
    INVESTIGATION_ATTEMPTS ||--o{ ANALYSIS_USAGE : "records tokens"
    INCIDENT_ANALYSES ||--o{ ANALYSIS_FEEDBACK : "reviewed via"
```

## Tables Overview

| Table | Purpose | Key Constraints & Indexes |
| --- | --- | --- |
| `project_ai_settings` | Per-project AI toggle, auto-trigger severities, preferred provider/model, and daily/monthly token quotas | PK `project_id`, `chk_project_ai_max_jobs (>= 1)`, `chk_project_ai_budget (>= 1000)` |
| `investigation_jobs` | Durable state machine & lease tracking for `QUEUED`, `RUNNING`, `RETRY_SCHEDULED`, `COMPLETED`, `FAILED`, `CANCELLED` jobs | Partial unique indexes `uq_investigation_jobs_auto_event` & `uq_investigation_jobs_manual_idempotency`; partial poll index `idx_investigation_jobs_poll`; expired lease index `idx_investigation_jobs_expired_lease` |
| `investigation_attempts` | Per-attempt telemetry, provider metadata, request IDs, tool call counts, and sanitized error summaries | Unique `(job_id, attempt_number)` |
| `incident_analyses` | Validated immutable AI analysis results (`structured_result` JSONB + queryable metadata) | `UNIQUE (job_id)`, `chk_incident_analyses_status IN ('HYPOTHESES_AVAILABLE', 'INSUFFICIENT_EVIDENCE')` |
| `analysis_evidence` | Exact snapshot of every `E1..En` evidence item exposed to the LLM during that job | `UNIQUE (job_id, evidence_identifier)` |
| `analysis_usage` | Token counts, provider billing metadata source (`PROVIDER_REPORTED` \| `ESTIMATED` \| `UNAVAILABLE`), pricing version, and estimated USD cost | Indexed on `(project_id, created_at DESC)` |
| `analysis_feedback` | Human reviewer evaluations, star ratings (`1..5`), rejected hypothesis references, and sanitized comments | `chk_analysis_feedback_type`, `chk_analysis_feedback_rating` |

## Idempotency & Concurrency Indexes

- `uq_investigation_jobs_auto_event`: `(incident_id, trigger_event_id, context_revision) WHERE trigger_event_id IS NOT NULL` guarantees redelivered `INCIDENT_CREATED` Kafka messages never spawn duplicate automatic investigations.
- `uq_investigation_jobs_manual_idempotency`: `(project_id, incident_id, idempotency_key) WHERE idempotency_key IS NOT NULL` makes manual retries safe.
- `FOR UPDATE SKIP LOCKED` claims rows matching `idx_investigation_jobs_poll` (`status IN ('QUEUED', 'RETRY_SCHEDULED') AND next_attempt_at <= NOW()`).
