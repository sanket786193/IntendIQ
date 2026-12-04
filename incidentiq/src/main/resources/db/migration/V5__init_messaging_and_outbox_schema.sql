-- Phase 05: Transactional Outbox, Idempotent Consumer Receipts & Processed Log Projection

CREATE TABLE outbox_events (
    id              UUID         PRIMARY KEY,
    event_type      VARCHAR(100) NOT NULL,
    schema_version  INTEGER      NOT NULL,
    aggregate_type  VARCHAR(100) NOT NULL,
    aggregate_id    UUID         NOT NULL,
    project_id      UUID         NOT NULL,
    service_id      UUID         NOT NULL,
    topic           VARCHAR(200) NOT NULL,
    partition_key   VARCHAR(255) NOT NULL,
    payload         JSONB        NOT NULL,
    status          VARCHAR(30)  NOT NULL,
    attempt_count   INTEGER      NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    claimed_by      VARCHAR(100),
    claim_token     UUID,
    claimed_until   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL,
    published_at    TIMESTAMPTZ,
    last_error      TEXT,
    replay_count    INTEGER      NOT NULL DEFAULT 0,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_outbox_aggregate_event UNIQUE (aggregate_type, aggregate_id, event_type),
    CONSTRAINT chk_outbox_events_status CHECK (status IN ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED')),
    CONSTRAINT chk_outbox_events_schema_version CHECK (schema_version >= 1),
    CONSTRAINT chk_outbox_events_attempt_count CHECK (attempt_count >= 0),
    CONSTRAINT chk_outbox_events_replay_count CHECK (replay_count >= 0)
);

-- Partial indexes tailored to hot polling, lease recovery, retention, and failure queries
CREATE INDEX idx_outbox_events_pending_poll
    ON outbox_events (next_attempt_at, created_at)
    WHERE status = 'PENDING';

CREATE INDEX idx_outbox_events_processing_lease
    ON outbox_events (claimed_until)
    WHERE status = 'PROCESSING';

CREATE INDEX idx_outbox_events_published_at
    ON outbox_events (published_at)
    WHERE status = 'PUBLISHED';

CREATE INDEX idx_outbox_events_failed_created
    ON outbox_events (created_at DESC)
    WHERE status = 'FAILED';

CREATE TABLE consumer_receipts (
    consumer_name    VARCHAR(150) NOT NULL,
    event_id         UUID         NOT NULL,
    topic            VARCHAR(200) NOT NULL,
    partition_number INTEGER,
    kafka_offset     BIGINT,
    processed_at     TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (consumer_name, event_id)
);

CREATE INDEX idx_consumer_receipts_processed_at
    ON consumer_receipts (processed_at);

CREATE TABLE processed_log_projections (
    event_id        UUID         PRIMARY KEY,
    log_id          UUID         NOT NULL,
    project_id      UUID         NOT NULL,
    service_id      UUID         NOT NULL,
    environment     VARCHAR(30)  NOT NULL,
    level           VARCHAR(10)  NOT NULL,
    source_event_id VARCHAR(128) NOT NULL,
    correlation_id  VARCHAR(128),
    trace_id        VARCHAR(32),
    occurred_at     TIMESTAMPTZ  NOT NULL,
    processed_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_processed_log_projections_log UNIQUE (log_id),
    CONSTRAINT chk_processed_log_projections_level CHECK (level IN ('TRACE', 'DEBUG', 'INFO', 'WARN', 'ERROR', 'FATAL'))
);

CREATE INDEX idx_processed_log_projections_project_processed
    ON processed_log_projections (project_id, processed_at DESC);

CREATE INDEX idx_processed_log_projections_service_processed
    ON processed_log_projections (service_id, processed_at DESC);
