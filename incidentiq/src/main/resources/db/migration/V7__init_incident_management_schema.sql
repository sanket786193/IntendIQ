-- Phase 07: Incident Lifecycle Management Schema & Multi-Transition Outbox Support

-- Allow multiple lifecycle events per INCIDENT aggregate version while keeping single-emission
-- deduplication intact for event_sequence = 0 (LOG_INGESTED, INCIDENT_DETECTED, INCIDENT_CREATED).
ALTER TABLE outbox_events
    ADD COLUMN event_sequence BIGINT NOT NULL DEFAULT 0;

ALTER TABLE outbox_events
    DROP CONSTRAINT uq_outbox_aggregate_event;

ALTER TABLE outbox_events
    ADD CONSTRAINT uq_outbox_aggregate_event_seq UNIQUE (aggregate_type, aggregate_id, event_type, event_sequence);

-- Concurrency-safe per-project monotonic incident reference sequence
CREATE TABLE incident_reference_counters (
    project_id  UUID   PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    next_number BIGINT NOT NULL DEFAULT 1,
    CONSTRAINT chk_incident_ref_counter_positive CHECK (next_number >= 1)
);

CREATE TABLE incidents (
    id                            UUID             PRIMARY KEY,
    project_id                    UUID             NOT NULL,
    service_id                    UUID             NOT NULL,
    incident_reference            VARCHAR(50)      NOT NULL,
    title                         VARCHAR(255)     NOT NULL,
    description                   TEXT,
    source                        VARCHAR(30)      NOT NULL,
    status                        VARCHAR(30)      NOT NULL,
    severity                      VARCHAR(20)      NOT NULL,
    original_severity             VARCHAR(20)      NOT NULL,
    environment                   VARCHAR(30)      NOT NULL,
    assigned_to                   UUID             REFERENCES users (id) ON DELETE SET NULL,
    primary_detection_candidate_id UUID            REFERENCES detection_candidates (id) ON DELETE SET NULL,
    primary_detection_episode_id  UUID,
    fingerprint                   VARCHAR(64),
    detection_rule_id             UUID,
    detection_rule_type           VARCHAR(50),
    detection_observed_value      DOUBLE PRECISION,
    detection_threshold           DOUBLE PRECISION,
    detection_window_seconds      INTEGER,
    detection_recovered_at        TIMESTAMPTZ,
    detection_recovery_reason     TEXT,
    investigation_summary         TEXT,
    suspected_cause               TEXT,
    mitigation_summary            TEXT,
    merged_into_incident_id       UUID             REFERENCES incidents (id) ON DELETE SET NULL,
    manual_idempotency_key        VARCHAR(128),
    first_observed_at             TIMESTAMPTZ,
    created_at                    TIMESTAMPTZ      NOT NULL,
    acknowledged_at               TIMESTAMPTZ,
    acknowledged_by               UUID             REFERENCES users (id) ON DELETE SET NULL,
    investigation_started_at      TIMESTAMPTZ,
    mitigated_at                  TIMESTAMPTZ,
    resolved_at                   TIMESTAMPTZ,
    last_activity_at              TIMESTAMPTZ      NOT NULL,
    reopen_count                  INTEGER          NOT NULL DEFAULT 0,
    created_by                    UUID             REFERENCES users (id) ON DELETE SET NULL,
    updated_at                    TIMESTAMPTZ      NOT NULL,
    version                       BIGINT           NOT NULL DEFAULT 0,
    CONSTRAINT fk_incidents_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_incidents_service FOREIGN KEY (project_id, service_id) REFERENCES monitored_services (project_id, id) ON DELETE CASCADE,
    CONSTRAINT uq_incidents_project_reference UNIQUE (project_id, incident_reference),
    CONSTRAINT chk_incidents_source CHECK (source IN ('AUTOMATIC', 'MANUAL')),
    CONSTRAINT chk_incidents_status CHECK (status IN ('OPEN', 'ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED', 'RESOLVED', 'MERGED')),
    CONSTRAINT chk_incidents_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_incidents_original_severity CHECK (original_severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_incidents_environment CHECK (environment IN ('DEVELOPMENT', 'STAGING', 'PRODUCTION')),
    CONSTRAINT chk_incidents_reopen_count CHECK (reopen_count >= 0),
    CONSTRAINT chk_incidents_no_self_merge CHECK (merged_into_incident_id IS NULL OR merged_into_incident_id <> id)
);

-- At most one incident may originate from any single detection episode
CREATE UNIQUE INDEX uq_incidents_primary_episode
    ON incidents (primary_detection_episode_id)
    WHERE primary_detection_episode_id IS NOT NULL;

-- Safe retry idempotency for manual incident submissions
CREATE UNIQUE INDEX uq_incidents_manual_idempotency
    ON incidents (project_id, manual_idempotency_key)
    WHERE manual_idempotency_key IS NOT NULL;

CREATE INDEX idx_incidents_project_status_created
    ON incidents (project_id, status, created_at DESC, id DESC);

CREATE INDEX idx_incidents_project_severity_created
    ON incidents (project_id, severity, created_at DESC, id DESC);

CREATE INDEX idx_incidents_project_assigned_status
    ON incidents (project_id, assigned_to, status);

CREATE INDEX idx_incidents_project_service_created
    ON incidents (project_id, service_id, created_at DESC);

CREATE TABLE incident_detection_links (
    id                     UUID        PRIMARY KEY,
    incident_id            UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    detection_candidate_id UUID        NOT NULL REFERENCES detection_candidates (id) ON DELETE CASCADE,
    detection_episode_id   UUID        NOT NULL,
    detection_rule_id      UUID,
    rule_revision          INTEGER,
    fingerprint            VARCHAR(64),
    associated_at          TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_incident_detection_links_episode UNIQUE (detection_episode_id)
);

CREATE INDEX idx_incident_detection_links_incident
    ON incident_detection_links (incident_id, associated_at DESC);

CREATE TABLE incident_assignments (
    id                   UUID        PRIMARY KEY,
    incident_id          UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    previous_assignee_id UUID        REFERENCES users (id) ON DELETE SET NULL,
    new_assignee_id      UUID        REFERENCES users (id) ON DELETE SET NULL,
    assigned_by          UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    reason               TEXT,
    assigned_at          TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_incident_assignments_incident
    ON incident_assignments (incident_id, assigned_at DESC, id DESC);

CREATE TABLE incident_timeline (
    id              UUID         PRIMARY KEY,
    incident_id     UUID         NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    event_type      VARCHAR(100) NOT NULL,
    actor_type      VARCHAR(20)  NOT NULL,
    actor_id        UUID,
    previous_status VARCHAR(30),
    new_status      VARCHAR(30),
    summary         TEXT         NOT NULL,
    metadata        JSONB        NOT NULL DEFAULT '{}'::jsonb,
    correlation_id  VARCHAR(128),
    dedup_key       VARCHAR(160),
    occurred_at     TIMESTAMPTZ  NOT NULL,
    recorded_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_incident_timeline_actor_type CHECK (actor_type IN ('USER', 'SYSTEM'))
);

CREATE INDEX idx_incident_timeline_incident_occurred
    ON incident_timeline (incident_id, occurred_at ASC, id ASC);

CREATE UNIQUE INDEX uq_incident_timeline_dedup
    ON incident_timeline (incident_id, dedup_key)
    WHERE dedup_key IS NOT NULL;

CREATE TABLE incident_comments (
    id           UUID        PRIMARY KEY,
    incident_id  UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    author_id    UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    comment_type VARCHAR(30) NOT NULL,
    content      TEXT        NOT NULL,
    edited       BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ,
    deleted_at   TIMESTAMPTZ,
    version      BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT chk_incident_comments_type CHECK (comment_type IN ('COMMENT', 'INVESTIGATION_NOTE', 'MITIGATION_NOTE', 'RESOLUTION_NOTE'))
);

CREATE INDEX idx_incident_comments_incident_created
    ON incident_comments (incident_id, created_at ASC, id ASC);

CREATE TABLE incident_evidence (
    id                 UUID         PRIMARY KEY,
    incident_id        UUID         NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    evidence_type      VARCHAR(50)  NOT NULL,
    source_resource_id VARCHAR(128) NOT NULL,
    sanitized_summary  TEXT         NOT NULL,
    source_timestamp   TIMESTAMPTZ,
    associated_by      UUID,
    associated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_incident_evidence_unique_source UNIQUE (incident_id, evidence_type, source_resource_id),
    CONSTRAINT chk_incident_evidence_type CHECK (evidence_type IN ('LOG_EVENT', 'DETECTION_CANDIDATE', 'TRACE_REFERENCE', 'MANUAL_NOTE', 'METRIC_SNAPSHOT'))
);

CREATE INDEX idx_incident_evidence_incident_assoc
    ON incident_evidence (incident_id, associated_at DESC, id DESC);

CREATE TABLE incident_response_cycles (
    id              UUID        PRIMARY KEY,
    incident_id     UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    cycle_number    INTEGER     NOT NULL,
    opened_at       TIMESTAMPTZ NOT NULL,
    acknowledged_at TIMESTAMPTZ,
    mitigated_at    TIMESTAMPTZ,
    resolved_at     TIMESTAMPTZ,
    CONSTRAINT uq_incident_response_cycles_num UNIQUE (incident_id, cycle_number),
    CONSTRAINT chk_incident_response_cycles_num CHECK (cycle_number >= 1)
);

CREATE TABLE incident_resolutions (
    id                         UUID        PRIMARY KEY,
    incident_id                UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    response_cycle_id          UUID        NOT NULL REFERENCES incident_response_cycles (id) ON DELETE CASCADE,
    resolution_summary         TEXT        NOT NULL,
    root_cause                 TEXT,
    root_cause_status          VARCHAR(30) NOT NULL,
    resolution_category        VARCHAR(50) NOT NULL,
    remediation_actions        TEXT,
    prevention_recommendations TEXT,
    follow_up_required         BOOLEAN     NOT NULL DEFAULT FALSE,
    resolved_by                UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    resolved_at                TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_incident_resolutions_rc_status CHECK (root_cause_status IN ('UNKNOWN', 'SUSPECTED', 'CONFIRMED')),
    CONSTRAINT chk_incident_resolutions_category CHECK (resolution_category IN ('CODE_FIX', 'CONFIG_CHANGE', 'INFRASTRUCTURE', 'ROLLBACK', 'EXTERNAL_DEPENDENCY', 'FALSE_POSITIVE', 'OTHER'))
);

CREATE INDEX idx_incident_resolutions_incident_resolved
    ON incident_resolutions (incident_id, resolved_at DESC);

CREATE TABLE incident_postmortems (
    id                      UUID        PRIMARY KEY,
    incident_id             UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    response_cycle_id       UUID        REFERENCES incident_response_cycles (id) ON DELETE SET NULL,
    summary                 TEXT        NOT NULL,
    impact_description      TEXT,
    root_cause              TEXT,
    contributing_factors    TEXT,
    detection_effectiveness TEXT,
    mitigation_actions      TEXT,
    resolution_actions      TEXT,
    lessons_learned         TEXT,
    preventive_actions      JSONB       NOT NULL DEFAULT '[]'::jsonb,
    follow_up_owner         UUID        REFERENCES users (id) ON DELETE SET NULL,
    follow_up_due_date      DATE,
    status                  VARCHAR(30) NOT NULL,
    created_by              UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    updated_by              UUID        REFERENCES users (id) ON DELETE SET NULL,
    created_at              TIMESTAMPTZ NOT NULL,
    updated_at              TIMESTAMPTZ NOT NULL,
    version                 BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_incident_postmortem_incident UNIQUE (incident_id),
    CONSTRAINT chk_incident_postmortems_status CHECK (status IN ('DRAFT', 'FINALIZED'))
);

CREATE TABLE incident_relationships (
    source_incident_id UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    target_incident_id UUID        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    relationship_type  VARCHAR(30) NOT NULL,
    reason             TEXT,
    created_by         UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at         TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (source_incident_id, target_incident_id, relationship_type),
    CONSTRAINT chk_incident_relationships_not_self CHECK (source_incident_id <> target_incident_id),
    CONSTRAINT chk_incident_relationships_type CHECK (relationship_type IN ('RELATED_TO', 'DUPLICATE_OF'))
);
