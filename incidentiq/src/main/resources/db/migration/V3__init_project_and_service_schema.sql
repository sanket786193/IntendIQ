-- Phase 03: Project Management, Membership, Monitored Services, Service Credentials & Audit Trail

CREATE TABLE projects (
    id          UUID         PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    slug        VARCHAR(150) NOT NULL,
    description TEXT,
    status      VARCHAR(30)  NOT NULL,
    created_by  UUID         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    archived_at TIMESTAMPTZ,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_projects_slug UNIQUE (slug),
    CONSTRAINT chk_projects_status CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT fk_projects_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE INDEX idx_projects_status ON projects (status);

CREATE TABLE project_members (
    project_id  UUID        NOT NULL,
    user_id     UUID        NOT NULL,
    role        VARCHAR(30) NOT NULL,
    assigned_by UUID,
    joined_at   TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_project_members PRIMARY KEY (project_id, user_id),
    CONSTRAINT chk_project_members_role CHECK (role IN ('OWNER', 'MAINTAINER', 'RESPONDER', 'VIEWER')),
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_project_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_project_members_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_project_members_user_id ON project_members (user_id);

CREATE TABLE monitored_services (
    id               UUID         PRIMARY KEY,
    project_id       UUID         NOT NULL,
    name             VARCHAR(150) NOT NULL,
    slug             VARCHAR(150) NOT NULL,
    description      TEXT,
    environment      VARCHAR(30)  NOT NULL,
    technology_stack VARCHAR(150),
    service_version  VARCHAR(100),
    status           VARCHAR(30)  NOT NULL,
    created_by       UUID         NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    archived_at      TIMESTAMPTZ,
    version          BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_monitored_services_project_slug_env UNIQUE (project_id, slug, environment),
    CONSTRAINT chk_monitored_services_environment CHECK (environment IN ('DEVELOPMENT', 'STAGING', 'PRODUCTION')),
    CONSTRAINT chk_monitored_services_status CHECK (status IN ('ACTIVE', 'DISABLED', 'ARCHIVED')),
    CONSTRAINT fk_monitored_services_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_monitored_services_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE INDEX idx_monitored_services_project_env_status ON monitored_services (project_id, environment, status);

CREATE TABLE service_credentials (
    id              UUID         PRIMARY KEY,
    service_id      UUID         NOT NULL,
    key_identifier  VARCHAR(100) NOT NULL,
    secret_hash     VARCHAR(255) NOT NULL,
    display_prefix  VARCHAR(50)  NOT NULL,
    name            VARCHAR(100),
    status          VARCHAR(30)  NOT NULL,
    created_by      UUID         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    expires_at      TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    last_used_at    TIMESTAMPTZ,
    rotated_from_id UUID,
    CONSTRAINT uq_service_credentials_key_identifier UNIQUE (key_identifier),
    CONSTRAINT chk_service_credentials_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT fk_service_credentials_service FOREIGN KEY (service_id) REFERENCES monitored_services (id) ON DELETE CASCADE,
    CONSTRAINT fk_service_credentials_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_service_credentials_rotated_from FOREIGN KEY (rotated_from_id) REFERENCES service_credentials (id) ON DELETE SET NULL
);

CREATE INDEX idx_service_credentials_service_status ON service_credentials (service_id, status);
CREATE INDEX idx_service_credentials_expires_at ON service_credentials (expires_at);

CREATE TABLE project_audit_logs (
    id             UUID         PRIMARY KEY,
    acting_user_id UUID         NOT NULL,
    project_id     UUID         NOT NULL,
    service_id     UUID,
    action         VARCHAR(100) NOT NULL,
    resource_type  VARCHAR(50)  NOT NULL,
    resource_id    UUID         NOT NULL,
    outcome        VARCHAR(30)  NOT NULL,
    correlation_id VARCHAR(100),
    metadata       JSONB,
    created_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_project_audit_logs_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE', 'DENIED'))
);

CREATE INDEX idx_project_audit_logs_project_created ON project_audit_logs (project_id, created_at DESC);
CREATE INDEX idx_project_audit_logs_service_id ON project_audit_logs (service_id);
