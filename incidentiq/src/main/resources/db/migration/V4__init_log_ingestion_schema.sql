-- Phase 04: High-Throughput Log Ingestion Schema

-- Support composite foreign key ensuring log_events.service_id always belongs to log_events.project_id
ALTER TABLE monitored_services
    ADD CONSTRAINT uq_monitored_services_project_id_id UNIQUE (project_id, id);

CREATE TABLE log_events (
    id                  UUID         PRIMARY KEY,
    event_id            VARCHAR(128) NOT NULL,
    project_id          UUID         NOT NULL,
    service_id          UUID         NOT NULL,
    environment         VARCHAR(30)  NOT NULL,
    level               VARCHAR(10)  NOT NULL,
    message             TEXT         NOT NULL,
    logger_name         VARCHAR(255),
    thread_name         VARCHAR(255),
    trace_id            VARCHAR(32),
    span_id             VARCHAR(16),
    correlation_id      VARCHAR(128),
    exception_type      VARCHAR(255),
    stack_trace         TEXT,
    attributes          JSONB        NOT NULL DEFAULT '{}'::jsonb,
    service_version     VARCHAR(100),
    content_fingerprint VARCHAR(64)  NOT NULL,
    occurred_at         TIMESTAMPTZ  NOT NULL,
    ingested_at         TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_log_service_event UNIQUE (service_id, event_id),
    CONSTRAINT chk_log_events_level CHECK (level IN ('TRACE', 'DEBUG', 'INFO', 'WARN', 'ERROR', 'FATAL')),
    CONSTRAINT chk_log_events_environment CHECK (environment IN ('DEVELOPMENT', 'STAGING', 'PRODUCTION')),
    CONSTRAINT fk_log_events_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_log_events_service FOREIGN KEY (project_id, service_id) REFERENCES monitored_services (project_id, id) ON DELETE CASCADE
);

-- Query-driven indexes (avoiding redundant index on (service_id, event_id) covered by uq_log_service_event)
CREATE INDEX idx_log_events_project_occurred_id ON log_events (project_id, occurred_at DESC, id DESC);
CREATE INDEX idx_log_events_service_occurred_id ON log_events (service_id, occurred_at DESC, id DESC);
CREATE INDEX idx_log_events_project_level_occurred ON log_events (project_id, level, occurred_at DESC);
CREATE INDEX idx_log_events_project_trace_occurred ON log_events (project_id, trace_id, occurred_at DESC);
CREATE INDEX idx_log_events_project_corr_occurred ON log_events (project_id, correlation_id, occurred_at DESC);
CREATE INDEX idx_log_events_ingested_at ON log_events (ingested_at);
