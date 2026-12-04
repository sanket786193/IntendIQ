-- Phase 06: Intelligent Rule-Based Incident Detection Schema

CREATE TABLE detection_rules (
    id                 UUID         PRIMARY KEY,
    project_id         UUID         NOT NULL,
    service_id         UUID,
    name               VARCHAR(150) NOT NULL,
    description        TEXT,
    rule_type          VARCHAR(50)  NOT NULL,
    status             VARCHAR(30)  NOT NULL,
    environment        VARCHAR(30),
    conditions         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    grouping_strategy  VARCHAR(50)  NOT NULL,
    threshold_config   JSONB        NOT NULL DEFAULT '{}'::jsonb,
    window_seconds     INTEGER      NOT NULL,
    minimum_samples    INTEGER      NOT NULL DEFAULT 1,
    severity           VARCHAR(20)  NOT NULL,
    cooldown_seconds   INTEGER      NOT NULL DEFAULT 300,
    recovery_config    JSONB        NOT NULL DEFAULT '{}'::jsonb,
    suppressed_until   TIMESTAMPTZ,
    revision           INTEGER      NOT NULL DEFAULT 1,
    created_by         UUID         NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_detection_rules_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_detection_rules_service FOREIGN KEY (project_id, service_id) REFERENCES monitored_services (project_id, id) ON DELETE CASCADE,
    CONSTRAINT chk_detection_rules_type CHECK (rule_type IN ('ERROR_COUNT', 'ERROR_RATE', 'LATENCY_THRESHOLD', 'CRITICAL_EVENT')),
    CONSTRAINT chk_detection_rules_status CHECK (status IN ('ACTIVE', 'DISABLED', 'ARCHIVED')),
    CONSTRAINT chk_detection_rules_environment CHECK (environment IS NULL OR environment IN ('DEVELOPMENT', 'STAGING', 'PRODUCTION')),
    CONSTRAINT chk_detection_rules_grouping CHECK (grouping_strategy IN ('SERVICE', 'ERROR_FINGERPRINT', 'TRACE_ID')),
    CONSTRAINT chk_detection_rules_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_detection_rules_window CHECK (window_seconds >= 1),
    CONSTRAINT chk_detection_rules_min_samples CHECK (minimum_samples >= 1),
    CONSTRAINT chk_detection_rules_cooldown CHECK (cooldown_seconds >= 0),
    CONSTRAINT chk_detection_rules_revision CHECK (revision >= 1)
);

CREATE UNIQUE INDEX uq_detection_rules_project_name_nonarchived
    ON detection_rules (project_id, LOWER(name))
    WHERE status <> 'ARCHIVED';

CREATE INDEX idx_detection_rules_project_status
    ON detection_rules (project_id, status, rule_type);

CREATE TABLE detection_observations (
    rule_id              UUID         NOT NULL REFERENCES detection_rules (id) ON DELETE CASCADE,
    rule_revision        INTEGER      NOT NULL,
    grouping_fingerprint VARCHAR(64)  NOT NULL,
    dedup_key            VARCHAR(160) NOT NULL,
    project_id           UUID         NOT NULL,
    service_id           UUID         NOT NULL,
    environment          VARCHAR(30)  NOT NULL,
    source_log_id        UUID         NOT NULL,
    source_event_id      VARCHAR(128) NOT NULL,
    sanitized_summary    VARCHAR(512) NOT NULL,
    occurred_at          TIMESTAMPTZ  NOT NULL,
    is_sample            BOOLEAN      NOT NULL DEFAULT FALSE,
    is_error             BOOLEAN      NOT NULL DEFAULT FALSE,
    is_latency_violation BOOLEAN      NOT NULL DEFAULT FALSE,
    duration_ms          BIGINT,
    PRIMARY KEY (rule_id, rule_revision, grouping_fingerprint, dedup_key)
);

CREATE INDEX idx_detection_obs_window_lookup
    ON detection_observations (rule_id, rule_revision, grouping_fingerprint, occurred_at DESC);

CREATE INDEX idx_detection_obs_occurred_at
    ON detection_observations (occurred_at);

CREATE TABLE detection_states (
    id                       UUID        PRIMARY KEY,
    rule_id                  UUID        NOT NULL REFERENCES detection_rules (id) ON DELETE CASCADE,
    rule_revision            INTEGER     NOT NULL,
    project_id               UUID        NOT NULL,
    service_id               UUID        NOT NULL,
    environment              VARCHAR(30) NOT NULL,
    grouping_fingerprint     VARCHAR(64) NOT NULL,
    active_episode_id        UUID,
    current_state            VARCHAR(30) NOT NULL,
    last_evaluation_at       TIMESTAMPTZ NOT NULL,
    last_observation_at      TIMESTAMPTZ,
    last_emitted_at          TIMESTAMPTZ,
    recovery_candidate_since TIMESTAMPTZ,
    version                  BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_detection_state_group UNIQUE (project_id, service_id, environment, rule_id, rule_revision, grouping_fingerprint),
    CONSTRAINT chk_detection_states_status CHECK (current_state IN ('IDLE', 'ACTIVE', 'RECOVERED'))
);

CREATE INDEX idx_detection_states_active_recovery
    ON detection_states (current_state, last_evaluation_at)
    WHERE current_state = 'ACTIVE';

CREATE INDEX idx_detection_states_rule_group_count
    ON detection_states (rule_id, rule_revision);

CREATE TABLE detection_candidates (
    id                  UUID             PRIMARY KEY,
    episode_id          UUID             NOT NULL,
    project_id          UUID             NOT NULL,
    service_id          UUID             NOT NULL,
    environment         VARCHAR(30)      NOT NULL,
    rule_id             UUID             NOT NULL REFERENCES detection_rules (id) ON DELETE CASCADE,
    rule_revision       INTEGER          NOT NULL,
    rule_type           VARCHAR(50)      NOT NULL,
    fingerprint         VARCHAR(64)      NOT NULL,
    fingerprint_version INTEGER          NOT NULL DEFAULT 1,
    severity            VARCHAR(20)      NOT NULL,
    reason              TEXT             NOT NULL,
    observed_value      DOUBLE PRECISION NOT NULL,
    threshold_snapshot  JSONB            NOT NULL DEFAULT '{}'::jsonb,
    window_start        TIMESTAMPTZ      NOT NULL,
    window_end          TIMESTAMPTZ      NOT NULL,
    occurrence_count    BIGINT           NOT NULL DEFAULT 1,
    first_detected_at   TIMESTAMPTZ      NOT NULL,
    last_observed_at    TIMESTAMPTZ      NOT NULL,
    recovered_at        TIMESTAMPTZ,
    recovery_reason     TEXT,
    state               VARCHAR(30)      NOT NULL,
    version             BIGINT           NOT NULL DEFAULT 0,
    CONSTRAINT uq_detection_candidates_episode UNIQUE (episode_id),
    CONSTRAINT chk_detection_candidates_state CHECK (state IN ('ACTIVE', 'RECOVERED')),
    CONSTRAINT chk_detection_candidates_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

-- Enforces at most one ACTIVE episode per rule revision & grouping fingerprint
CREATE UNIQUE INDEX uq_detection_candidates_active_episode
    ON detection_candidates (project_id, service_id, environment, rule_id, rule_revision, fingerprint)
    WHERE state = 'ACTIVE';

CREATE INDEX idx_detection_candidates_project_list
    ON detection_candidates (project_id, first_detected_at DESC, id DESC);

CREATE INDEX idx_detection_candidates_project_service_state
    ON detection_candidates (project_id, service_id, state, first_detected_at DESC);

CREATE TABLE detection_evidence (
    id                UUID         PRIMARY KEY,
    candidate_id      UUID         NOT NULL REFERENCES detection_candidates (id) ON DELETE CASCADE,
    source_log_id     UUID         NOT NULL,
    source_event_id   VARCHAR(128) NOT NULL,
    evidence_type     VARCHAR(50)  NOT NULL,
    sanitized_summary TEXT         NOT NULL,
    occurred_at       TIMESTAMPTZ  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_detection_evidence_candidate_log UNIQUE (candidate_id, source_log_id)
);

CREATE INDEX idx_detection_evidence_candidate_occurred
    ON detection_evidence (candidate_id, occurred_at DESC);
