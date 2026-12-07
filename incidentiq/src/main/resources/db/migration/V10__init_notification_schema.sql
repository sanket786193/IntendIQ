-- Phase 10: Event-Driven Notifications, Preferences, Integrations & Delivery Lifecycle

CREATE TABLE notifications (
    id                 UUID         PRIMARY KEY,
    project_id         UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    recipient_user_id  UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_type         VARCHAR(64)  NOT NULL,
    source_event_id    UUID         NOT NULL,
    resource_type      VARCHAR(40)  NOT NULL,
    resource_id        UUID         NOT NULL,
    incident_id        UUID         REFERENCES incidents (id) ON DELETE SET NULL,
    severity           VARCHAR(20)  NOT NULL,
    title              VARCHAR(255) NOT NULL,
    summary            TEXT         NOT NULL,
    action_url         VARCHAR(512) NOT NULL,
    payload            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    read_status        VARCHAR(20)  NOT NULL DEFAULT 'UNREAD',
    read_at            TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_notifications_recipient_event UNIQUE (project_id, recipient_user_id, source_event_id, event_type),
    CONSTRAINT chk_notifications_read_status CHECK (read_status IN ('UNREAD', 'READ'))
);

CREATE INDEX idx_notifications_user_inbox
    ON notifications (recipient_user_id, read_status, created_at DESC);

CREATE INDEX idx_notifications_project_recent
    ON notifications (project_id, created_at DESC);

CREATE TABLE notification_preferences (
    id                          UUID         PRIMARY KEY,
    user_id                     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    project_id                  UUID         REFERENCES projects (id) ON DELETE CASCADE,
    enabled_channels            TEXT         NOT NULL DEFAULT 'IN_APP,EMAIL',
    subscribed_event_types      TEXT         NOT NULL DEFAULT 'INCIDENT_CREATED,INCIDENT_ASSIGNED,INCIDENT_SEVERITY_CHANGED,INCIDENT_RESOLVED,INCIDENT_REOPENED,ANALYSIS_COMPLETED,ANALYSIS_FAILED,KNOWLEDGE_INDEXING_COMPLETED,KNOWLEDGE_INDEXING_FAILED',
    minimum_severity            VARCHAR(20)  NOT NULL DEFAULT 'LOW',
    quiet_hours_enabled         BOOLEAN      NOT NULL DEFAULT FALSE,
    quiet_hours_start_hhmm      VARCHAR(5),
    quiet_hours_end_hhmm        VARCHAR(5),
    timezone_id                 VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    critical_bypass_quiet_hours BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at                  TIMESTAMPTZ  NOT NULL,
    updated_at                  TIMESTAMPTZ  NOT NULL,
    version                     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_notif_pref_min_sev CHECK (minimum_severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE UNIQUE INDEX uq_notif_pref_user_project
    ON notification_preferences (user_id, COALESCE(project_id, '00000000-0000-0000-0000-000000000000'::uuid));

CREATE TABLE project_notification_integrations (
    id                      UUID         PRIMARY KEY,
    project_id              UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    channel_type            VARCHAR(20)  NOT NULL,
    name                    VARCHAR(120) NOT NULL,
    target_url              VARCHAR(512) NOT NULL,
    signing_secret_cipher   TEXT,
    subscribed_event_types  TEXT         NOT NULL,
    minimum_severity        VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    enabled                 BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by              UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at              TIMESTAMPTZ  NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL,
    version                 BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_proj_notif_int_channel CHECK (channel_type IN ('SLACK', 'WEBHOOK')),
    CONSTRAINT chk_proj_notif_int_sev CHECK (minimum_severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE INDEX idx_proj_notif_int_project
    ON project_notification_integrations (project_id, enabled, channel_type);

CREATE TABLE notification_deliveries (
    id                  UUID         PRIMARY KEY,
    idempotency_key     VARCHAR(200) NOT NULL UNIQUE,
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    notification_id     UUID         REFERENCES notifications (id) ON DELETE SET NULL,
    recipient_user_id   UUID         REFERENCES users (id) ON DELETE SET NULL,
    integration_id      UUID         REFERENCES project_notification_integrations (id) ON DELETE SET NULL,
    event_type          VARCHAR(64)  NOT NULL,
    source_event_id     UUID         NOT NULL,
    channel_type        VARCHAR(20)  NOT NULL,
    destination_masked  VARCHAR(255) NOT NULL,
    subject             VARCHAR(255) NOT NULL,
    body_text           TEXT         NOT NULL,
    body_html           TEXT,
    payload_json        TEXT,
    status              VARCHAR(30)  NOT NULL,
    attempt_count       INTEGER      NOT NULL DEFAULT 0,
    max_attempts        INTEGER      NOT NULL DEFAULT 5,
    next_attempt_at     TIMESTAMPTZ  NOT NULL,
    claimed_by          VARCHAR(100),
    claim_token         UUID,
    claimed_until       TIMESTAMPTZ,
    last_error_code     VARCHAR(80),
    last_error_summary  TEXT,
    sent_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ  NOT NULL,
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_notif_delivery_channel CHECK (channel_type IN ('IN_APP', 'EMAIL', 'SLACK', 'WEBHOOK')),
    CONSTRAINT chk_notif_delivery_status CHECK (status IN (
        'PENDING', 'PROCESSING', 'RETRY_SCHEDULED', 'SENT', 'FAILED', 'SUPPRESSED', 'DEAD_LETTER'
    )),
    CONSTRAINT chk_notif_delivery_attempts CHECK (attempt_count >= 0 AND max_attempts >= 1)
);

CREATE INDEX idx_notif_deliveries_poll
    ON notification_deliveries (status, next_attempt_at ASC, created_at ASC)
    WHERE status IN ('PENDING', 'RETRY_SCHEDULED');

CREATE INDEX idx_notif_deliveries_expired_lease
    ON notification_deliveries (status, claimed_until ASC)
    WHERE status = 'PROCESSING';

CREATE INDEX idx_notif_deliveries_project_recent
    ON notification_deliveries (project_id, created_at DESC);

CREATE TABLE notification_delivery_attempts (
    id              UUID         PRIMARY KEY,
    delivery_id     UUID         NOT NULL REFERENCES notification_deliveries (id) ON DELETE CASCADE,
    attempt_number  INTEGER      NOT NULL,
    worker_id       VARCHAR(100) NOT NULL,
    outcome         VARCHAR(30)  NOT NULL,
    error_code      VARCHAR(80),
    sanitized_error TEXT,
    duration_ms     BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_notif_delivery_attempts_delivery
    ON notification_delivery_attempts (delivery_id, attempt_number DESC);
