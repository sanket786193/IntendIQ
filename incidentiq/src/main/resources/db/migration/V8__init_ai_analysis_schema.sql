-- Phase 08: AI-Powered Root Cause Analysis & Investigation Schema

CREATE TABLE project_ai_settings (
    project_id            UUID         PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    ai_enabled            BOOLEAN      NOT NULL DEFAULT TRUE,
    auto_analysis_enabled BOOLEAN      NOT NULL DEFAULT TRUE,
    eligible_severities   VARCHAR(200) NOT NULL DEFAULT 'HIGH,CRITICAL',
    preferred_provider    VARCHAR(50),
    preferred_model       VARCHAR(150),
    monthly_token_budget  BIGINT,
    max_jobs_per_day      INTEGER      NOT NULL DEFAULT 200,
    updated_by            UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    updated_at            TIMESTAMPTZ  NOT NULL,
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_project_ai_max_jobs CHECK (max_jobs_per_day >= 1),
    CONSTRAINT chk_project_ai_budget CHECK (monthly_token_budget IS NULL OR monthly_token_budget >= 1000)
);

CREATE TABLE investigation_jobs (
    id                         UUID         PRIMARY KEY,
    project_id                 UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    incident_id                UUID         NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    service_id                 UUID         NOT NULL REFERENCES monitored_services (id) ON DELETE CASCADE,
    environment                VARCHAR(30)  NOT NULL,
    trigger_type               VARCHAR(30)  NOT NULL,
    trigger_event_id           UUID,
    idempotency_key            VARCHAR(128),
    context_revision           VARCHAR(100) NOT NULL,
    investigation_type         VARCHAR(50)  NOT NULL,
    include_timeline           BOOLEAN      NOT NULL DEFAULT TRUE,
    include_related_trace_logs BOOLEAN      NOT NULL DEFAULT TRUE,
    request_reason             TEXT,
    requested_by               UUID         REFERENCES users (id) ON DELETE SET NULL,
    status                     VARCHAR(30)  NOT NULL,
    provider                   VARCHAR(50)  NOT NULL,
    model_name                 VARCHAR(150) NOT NULL,
    prompt_version             VARCHAR(50)  NOT NULL,
    attempt_count              INTEGER      NOT NULL DEFAULT 0,
    max_attempts               INTEGER      NOT NULL DEFAULT 3,
    next_attempt_at            TIMESTAMPTZ  NOT NULL,
    claimed_by                 VARCHAR(100),
    claim_token                UUID,
    claimed_until              TIMESTAMPTZ,
    correlation_id             VARCHAR(128),
    created_at                 TIMESTAMPTZ  NOT NULL,
    started_at                 TIMESTAMPTZ,
    completed_at               TIMESTAMPTZ,
    failed_at                  TIMESTAMPTZ,
    cancelled_at               TIMESTAMPTZ,
    failure_code               VARCHAR(100),
    sanitized_error_summary    TEXT,
    version                    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_investigation_jobs_trigger CHECK (trigger_type IN ('AUTOMATIC', 'MANUAL')),
    CONSTRAINT chk_investigation_jobs_type CHECK (investigation_type IN ('ROOT_CAUSE_ANALYSIS', 'REANALYSIS', 'SUMMARY_ONLY')),
    CONSTRAINT chk_investigation_jobs_status CHECK (status IN ('QUEUED', 'RUNNING', 'RETRY_SCHEDULED', 'COMPLETED', 'FAILED', 'CANCELLED')),
    CONSTRAINT chk_investigation_jobs_provider CHECK (provider IN ('OPENAI', 'OLLAMA', 'TEST')),
    CONSTRAINT chk_investigation_jobs_attempts CHECK (attempt_count >= 0 AND max_attempts >= 1)
);

-- Prevent duplicate automatic investigation jobs for the same triggering event and context revision
CREATE UNIQUE INDEX uq_investigation_jobs_auto_event
    ON investigation_jobs (incident_id, trigger_event_id, context_revision)
    WHERE trigger_event_id IS NOT NULL;

-- Prevent duplicate manual investigation submissions on retry
CREATE UNIQUE INDEX uq_investigation_jobs_manual_idempotency
    ON investigation_jobs (project_id, incident_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX idx_investigation_jobs_poll
    ON investigation_jobs (status, next_attempt_at ASC, created_at ASC)
    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED');

CREATE INDEX idx_investigation_jobs_expired_lease
    ON investigation_jobs (status, claimed_until ASC)
    WHERE status = 'RUNNING';

CREATE INDEX idx_investigation_jobs_project_incident
    ON investigation_jobs (project_id, incident_id, created_at DESC);

CREATE TABLE investigation_attempts (
    id                      UUID         PRIMARY KEY,
    job_id                  UUID         NOT NULL REFERENCES investigation_jobs (id) ON DELETE CASCADE,
    attempt_number          INTEGER      NOT NULL,
    provider                VARCHAR(50)  NOT NULL,
    model_name              VARCHAR(150) NOT NULL,
    status                  VARCHAR(30)  NOT NULL,
    started_at              TIMESTAMPTZ  NOT NULL,
    completed_at            TIMESTAMPTZ,
    duration_ms             BIGINT,
    provider_request_id     VARCHAR(200),
    tool_calls_count        INTEGER      NOT NULL DEFAULT 0,
    failure_code            VARCHAR(100),
    sanitized_error_summary TEXT,
    CONSTRAINT uq_investigation_attempts_num UNIQUE (job_id, attempt_number),
    CONSTRAINT chk_investigation_attempts_num CHECK (attempt_number >= 1)
);

CREATE INDEX idx_investigation_attempts_job
    ON investigation_attempts (job_id, attempt_number DESC);

CREATE TABLE incident_analyses (
    id                UUID         PRIMARY KEY,
    job_id            UUID         NOT NULL UNIQUE REFERENCES investigation_jobs (id) ON DELETE CASCADE,
    project_id        UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    incident_id       UUID         NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    summary           TEXT         NOT NULL,
    analysis_status   VARCHAR(50)  NOT NULL,
    provider          VARCHAR(50)  NOT NULL,
    model_name        VARCHAR(150) NOT NULL,
    prompt_version    VARCHAR(50)  NOT NULL,
    context_hash      VARCHAR(64)  NOT NULL,
    context_truncated BOOLEAN      NOT NULL DEFAULT FALSE,
    structured_result JSONB        NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_incident_analyses_status CHECK (analysis_status IN ('HYPOTHESES_AVAILABLE', 'INSUFFICIENT_EVIDENCE'))
);

CREATE INDEX idx_incident_analyses_history
    ON incident_analyses (project_id, incident_id, created_at DESC, id DESC);

CREATE TABLE analysis_evidence (
    id                  UUID         PRIMARY KEY,
    job_id              UUID         NOT NULL REFERENCES investigation_jobs (id) ON DELETE CASCADE,
    evidence_identifier VARCHAR(50)  NOT NULL,
    evidence_type       VARCHAR(50)  NOT NULL,
    source_resource_id  VARCHAR(128) NOT NULL,
    sanitized_summary   TEXT         NOT NULL,
    source_timestamp    TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_analysis_evidence_ident UNIQUE (job_id, evidence_identifier)
);

CREATE INDEX idx_analysis_evidence_job
    ON analysis_evidence (job_id, evidence_identifier ASC);

CREATE TABLE analysis_usage (
    id              UUID           PRIMARY KEY,
    attempt_id      UUID           NOT NULL REFERENCES investigation_attempts (id) ON DELETE CASCADE,
    job_id          UUID           NOT NULL REFERENCES investigation_jobs (id) ON DELETE CASCADE,
    project_id      UUID           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    provider        VARCHAR(50)    NOT NULL,
    model_name      VARCHAR(150)   NOT NULL,
    input_tokens    BIGINT,
    output_tokens   BIGINT,
    total_tokens    BIGINT,
    estimated_cost  NUMERIC(14, 6),
    currency        VARCHAR(10)    NOT NULL DEFAULT 'USD',
    pricing_version VARCHAR(100),
    usage_source    VARCHAR(30)    NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_analysis_usage_source CHECK (usage_source IN ('PROVIDER_REPORTED', 'ESTIMATED', 'UNAVAILABLE'))
);

CREATE INDEX idx_analysis_usage_project_created
    ON analysis_usage (project_id, created_at DESC);

CREATE TABLE analysis_feedback (
    id                     UUID        PRIMARY KEY,
    analysis_id            UUID        NOT NULL REFERENCES incident_analyses (id) ON DELETE CASCADE,
    project_id             UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    reviewer_user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    feedback_type          VARCHAR(50) NOT NULL,
    rating                 INTEGER,
    rejected_hypothesis_id VARCHAR(100),
    comments               TEXT,
    created_at             TIMESTAMPTZ NOT NULL,
    updated_at             TIMESTAMPTZ,
    CONSTRAINT chk_analysis_feedback_type CHECK (feedback_type IN (
        'HELPFUL', 'NOT_HELPFUL', 'INCORRECT_HYPOTHESIS', 'INSUFFICIENT_EVIDENCE', 'UNSAFE_RECOMMENDATION'
    )),
    CONSTRAINT chk_analysis_feedback_rating CHECK (rating IS NULL OR (rating >= 1 AND rating <= 5))
);

CREATE INDEX idx_analysis_feedback_analysis
    ON analysis_feedback (analysis_id, created_at DESC);
