# 08 postgresql mastery

[Contents](README.md) · [09 kafka mastery](09-kafka-mastery.md) →

## From migration to query

Read V1 accounts, V2 seed roles, V3 tenants, V4 logs, V5 messaging, V6 detection, V7 incidents, V8 investigations, V9 retrieval, V10 delivery and V11 indexes. This is a reconstruction from Flyway files. No live catalog was queried. A primary key identifies a row. REFERENCES enforces a parent. UNIQUE arbitrates competing writes and CHECK rejects invalid row states. Only rely on constraints actually shown.

Atomicity ties a log to its publication intent. Consistency includes constraints plus application rules. Isolation controls interference. Durability concerns committed data under configured storage guarantees. MVCC lets readers use snapshots. PostgreSQL read committed prevents dirty reads of uncommitted writes but successive statements can see a changed row or new matching rows (phantoms). Repeatable read holds a stable snapshot while some write anomalies remain possible. Serializable may abort a transaction to preserve a serial outcome. Retry whole units safely. Do not infer a nondefault isolation level from @Transactional alone.

JPA helps map users and roles. JDBC makes locking and batch statements explicit. Follow the linked entities into their Spring Data interfaces. Tables represented by JDBC need no JPA entity. For each index ask which equality prefix, range or partial predicate the query satisfies. Evaluate EXPLAIN on representative isolated data before making speed claims.

### What anchors account integrity?

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · Schema keys and constraints arbitrate concurrent writes. A preliminary existence query cannot reserve a missing identity.

**Try it** — How do two registrations race? Write a counterexample before reading the answer key.

### Why a locking session read?

[RefreshTokenPersistenceAdapter](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/adapter/RefreshTokenPersistenceAdapter.java) · Concurrent sessions must agree on the current token state. An ordinary snapshot permits two readers of the same unused state.

**Try it** — Would JVM synchronization suffice? Write a counterexample before reading the answer key.

### Why use JDBC for logging?

[JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java) · Explicit statements control batch shape and conflict behavior. The adapter can distinguish inserted data from duplicates without managing an entity graph.

**Try it** — What limits a giant batch? Write a counterexample before reading the answer key.

### Why paginate by cursor?

[JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java) · Continue from ordered values rather than skipping an increasing prefix. The timestamp and ID provide a stable tie-breaker.

**Try it** — What if records arrive between pages? Write a counterexample before reading the answer key.

### What does SKIP LOCKED buy?

[JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java) · Workers can claim different available rows without queuing behind the same head. The ordered selection is for work distribution.

**Try it** — Can a later record publish first? Write a counterexample before reading the answer key.

### Why JSONB in the outbox?

[V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql) · Event payloads vary while routing and status fields remain relational. PostgreSQL stores structured values alongside searchable columns.

**Try it** — Should every payload field be indexed? Write a counterexample before reading the answer key.

### Why lock group state?

[JdbcDetectionStateRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionStateRepositoryAdapter.java) · Two samples can otherwise derive two episode decisions from the same predecessor. The engine orders rules before obtaining state locks.

**Try it** — Can ordering eliminate all deadlocks? Write a counterexample before reading the answer key.

### What supports keyword retrieval?

[JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java) · A generated search vector feeds a full-text predicate. The V9 GIN index can support membership while ranking still needs computation.

**Try it** — What about substring matching? Write a counterexample before reading the answer key.

### How would you validate a composite index?

[V11__phase11_performance_indexes.sql](../../src/main/resources/db/migration/V11__phase11_performance_indexes.sql) · Match equality prefixes, ranges and sort order to the concrete query. A suitable access path can avoid scanning unrelated tenants.

**Try it** — What if the planner chooses a sequential scan? Write a counterexample before reading the answer key.

### Can multiple reads disagree?

[JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java) · Read committed can use a fresh snapshot per statement. An overview and a separate list may observe different commits.

**Try it** — When would you change isolation? Write a counterexample before reading the answer key.

### Why cap Hikari connections?

[application.yml](../../src/main/resources/application.yml) · Each active connection consumes database resources. The base maximum defaults to 25 per pool and can be overridden.

**Try it** — What changes with four replicas? Write a counterexample before reading the answer key.

### How would you look for N+1?

[IncidentSupportHelper](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentSupportHelper.java) · Count SQL statements as the number of incident rows increases. Assignee mapping is a good place to inspect repeated identity lookups.

**Try it** — How can you reduce repeated work? Write a counterexample before reading the answer key.

### How do you extend the schema safely?

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · Add a new ordered Flyway version for new storage. V9 creates vector support and retrieval tables needed by indexing.

**Try it** — Does reverting a JAR revert Flyway? Write a counterexample before reading the answer key.

## Entity and repository map
- [InvestigationRepositoryPort](../../src/main/java/com/incidentiq/analysis/application/port/out/InvestigationRepositoryPort.java)
- [AuthAuditRepositoryPort](../../src/main/java/com/incidentiq/audit/application/port/out/AuthAuditRepositoryPort.java)
- [ResourceAuditRepositoryPort](../../src/main/java/com/incidentiq/audit/application/port/out/ResourceAuditRepositoryPort.java)
- [AuthAuditLogEntity](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/AuthAuditLogEntity.java)
- [ResourceAuditLogEntity](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/ResourceAuditLogEntity.java)
- [SpringDataAuthAuditLogRepository](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/repository/SpringDataAuthAuditLogRepository.java)
- [SpringDataResourceAuditLogRepository](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/repository/SpringDataResourceAuditLogRepository.java)
- [RefreshTokenRepositoryPort](../../src/main/java/com/incidentiq/auth/application/port/out/RefreshTokenRepositoryPort.java)
- [RefreshTokenEntity](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/entity/RefreshTokenEntity.java)
- [SpringDataRefreshTokenRepository](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/repository/SpringDataRefreshTokenRepository.java)
- [DetectionCandidateRepositoryPort](../../src/main/java/com/incidentiq/detection/application/port/out/DetectionCandidateRepositoryPort.java)
- [DetectionEvidenceRepositoryPort](../../src/main/java/com/incidentiq/detection/application/port/out/DetectionEvidenceRepositoryPort.java)
- [DetectionObservationRepositoryPort](../../src/main/java/com/incidentiq/detection/application/port/out/DetectionObservationRepositoryPort.java)
- [DetectionRuleRepositoryPort](../../src/main/java/com/incidentiq/detection/application/port/out/DetectionRuleRepositoryPort.java)
- [DetectionStateRepositoryPort](../../src/main/java/com/incidentiq/detection/application/port/out/DetectionStateRepositoryPort.java)
- [IncidentCommentRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentCommentRepositoryPort.java)
- [IncidentEvidenceRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentEvidenceRepositoryPort.java)
- [IncidentPostmortemRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentPostmortemRepositoryPort.java)
- [IncidentRelationshipRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentRelationshipRepositoryPort.java)
- [IncidentRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentRepositoryPort.java)
- [IncidentTimelineRepositoryPort](../../src/main/java/com/incidentiq/incident/application/port/out/IncidentTimelineRepositoryPort.java)
- [LogEventRepositoryPort](../../src/main/java/com/incidentiq/ingestion/application/port/out/LogEventRepositoryPort.java)
- [ConsumerReceiptRepositoryPort](../../src/main/java/com/incidentiq/messaging/application/port/out/ConsumerReceiptRepositoryPort.java)
- [OutboxRepositoryPort](../../src/main/java/com/incidentiq/messaging/application/port/out/OutboxRepositoryPort.java)
- [ProcessedLogProjectionRepositoryPort](../../src/main/java/com/incidentiq/messaging/application/port/out/ProcessedLogProjectionRepositoryPort.java)
- [NotificationRepositoryPort](../../src/main/java/com/incidentiq/notification/application/port/out/NotificationRepositoryPort.java)
- [ProjectMemberRepositoryPort](../../src/main/java/com/incidentiq/project/application/port/out/ProjectMemberRepositoryPort.java)
- [ProjectRepositoryPort](../../src/main/java/com/incidentiq/project/application/port/out/ProjectRepositoryPort.java)
- [ProjectEntity](../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectEntity.java)
- [ProjectMemberEntity](../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectMemberEntity.java)
- [SpringDataProjectMemberRepository](../../src/main/java/com/incidentiq/project/infrastructure/persistence/repository/SpringDataProjectMemberRepository.java)
- [SpringDataProjectRepository](../../src/main/java/com/incidentiq/project/infrastructure/persistence/repository/SpringDataProjectRepository.java)
- [KnowledgeRepositoryPort](../../src/main/java/com/incidentiq/rag/application/port/out/KnowledgeRepositoryPort.java)
- [ServiceCredentialRepositoryPort](../../src/main/java/com/incidentiq/service/application/port/out/ServiceCredentialRepositoryPort.java)
- [ServiceRepositoryPort](../../src/main/java/com/incidentiq/service/application/port/out/ServiceRepositoryPort.java)
- [MonitoredServiceEntity](../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/MonitoredServiceEntity.java)
- [ServiceCredentialEntity](../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/ServiceCredentialEntity.java)
- [SpringDataMonitoredServiceRepository](../../src/main/java/com/incidentiq/service/infrastructure/persistence/repository/SpringDataMonitoredServiceRepository.java)
- [SpringDataServiceCredentialRepository](../../src/main/java/com/incidentiq/service/infrastructure/persistence/repository/SpringDataServiceCredentialRepository.java)
- [UserRepositoryPort](../../src/main/java/com/incidentiq/user/application/port/out/UserRepositoryPort.java)
- [RoleEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/RoleEntity.java)
- [UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java)
- [UserRoleEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserRoleEntity.java)
- [SpringDataRoleRepository](../../src/main/java/com/incidentiq/user/infrastructure/persistence/repository/SpringDataRoleRepository.java)
- [SpringDataUserRepository](../../src/main/java/com/incidentiq/user/infrastructure/persistence/repository/SpringDataUserRepository.java)

## Schema reference · 52 tables
### users — Account identity and login status

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · [UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java)

```sql
CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    status        VARCHAR(30)  NOT NULL,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'DISABLED', 'LOCKED'))
);
```

### roles — Global authority catalog

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · [RoleEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/RoleEntity.java), [UserMapper](../../src/main/java/com/incidentiq/user/infrastructure/persistence/mapper/UserMapper.java)

```sql
CREATE TABLE roles (
    id          UUID         PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uq_roles_name UNIQUE (name)
);
```

### user_roles — Account to authority membership

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · [UserRoleEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserRoleEntity.java)

```sql
CREATE TABLE user_roles (
    user_id     UUID        NOT NULL,
    role_id     UUID        NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
);
CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);
```

### refresh_tokens — Single-use session lineage

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · [RefreshTokenEntity](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/entity/RefreshTokenEntity.java)

```sql
CREATE TABLE refresh_tokens (
    id                   UUID         PRIMARY KEY,
    user_id              UUID         NOT NULL,
    token_hash           VARCHAR(255) NOT NULL,
    family_id            UUID         NOT NULL,
    expires_at           TIMESTAMPTZ  NOT NULL,
    created_at           TIMESTAMPTZ  NOT NULL,
    used_at              TIMESTAMPTZ,
    revoked_at           TIMESTAMPTZ,
    replaced_by_token_id UUID,
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by_token_id) REFERENCES refresh_tokens (id) ON DELETE SET NULL
);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);
```

### auth_audit_logs — Authentication outcomes

[V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql) · [AuthAuditLogEntity](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/AuthAuditLogEntity.java)

```sql
CREATE TABLE auth_audit_logs (
    id             UUID         PRIMARY KEY,
    user_id        UUID,
    event_type     VARCHAR(100) NOT NULL,
    outcome        VARCHAR(30)  NOT NULL,
    correlation_id VARCHAR(100),
    metadata       JSONB,
    created_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_auth_audit_logs_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE', 'DENIED'))
);
CREATE INDEX idx_auth_audit_logs_user_id ON auth_audit_logs (user_id);
CREATE INDEX idx_auth_audit_logs_event_type ON auth_audit_logs (event_type);
CREATE INDEX idx_auth_audit_logs_correlation_id ON auth_audit_logs (correlation_id);
CREATE INDEX idx_auth_audit_logs_created_at ON auth_audit_logs (created_at);
```

### projects — Tenant metadata and lifecycle

[V3__init_project_and_service_schema.sql](../../src/main/resources/db/migration/V3__init_project_and_service_schema.sql) · [ProjectEntity](../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectEntity.java)

```sql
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
```

### project_members — Project-scoped permissions via role

[V3__init_project_and_service_schema.sql](../../src/main/resources/db/migration/V3__init_project_and_service_schema.sql) · [ProjectMemberEntity](../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectMemberEntity.java)

```sql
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
```

### monitored_services — Log producer inventory

[V3__init_project_and_service_schema.sql](../../src/main/resources/db/migration/V3__init_project_and_service_schema.sql) · [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java), [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java), [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java), [MonitoredServiceEntity](../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/MonitoredServiceEntity.java)

```sql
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
ALTER TABLE monitored_services
    ADD CONSTRAINT uq_monitored_services_project_id_id UNIQUE (project_id, id);
```

Query landmarks in those adapters

```java
                SELECT COUNT(*) FROM monitored_services
                FROM monitored_services s
```

### service_credentials — Service secret verifiers

[V3__init_project_and_service_schema.sql](../../src/main/resources/db/migration/V3__init_project_and_service_schema.sql) · [ServiceCredentialEntity](../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/ServiceCredentialEntity.java)

```sql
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
```

### project_audit_logs — Resource change history

[V3__init_project_and_service_schema.sql](../../src/main/resources/db/migration/V3__init_project_and_service_schema.sql) · [ResourceAuditLogEntity](../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/ResourceAuditLogEntity.java)

```sql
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
```

### log_events — Normalized incoming evidence

[V4__init_log_ingestion_schema.sql](../../src/main/resources/db/migration/V4__init_log_ingestion_schema.sql) · [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java), [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java), [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java)

```sql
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
CREATE INDEX idx_log_events_project_occurred_id ON log_events (project_id, occurred_at DESC, id DESC);
CREATE INDEX idx_log_events_service_occurred_id ON log_events (service_id, occurred_at DESC, id DESC);
CREATE INDEX idx_log_events_project_level_occurred ON log_events (project_id, level, occurred_at DESC);
CREATE INDEX idx_log_events_project_trace_occurred ON log_events (project_id, trace_id, occurred_at DESC);
CREATE INDEX idx_log_events_project_corr_occurred ON log_events (project_id, correlation_id, occurred_at DESC);
CREATE INDEX idx_log_events_ingested_at ON log_events (ingested_at);
CREATE INDEX IF NOT EXISTS idx_log_events_project_env_occurred
    ON log_events (project_id, environment, occurred_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_log_events_project_errors_occurred
    ON log_events (project_id, occurred_at DESC)
    WHERE level IN ('ERROR', 'FATAL');
```

Query landmarks in those adapters

```java
                FROM log_events
                FROM log_events
```

### outbox_events — Durable publication intent

[V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql) · [JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java)

```sql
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
ALTER TABLE outbox_events
    ADD COLUMN event_sequence BIGINT NOT NULL DEFAULT 0;
ALTER TABLE outbox_events
    DROP CONSTRAINT uq_outbox_aggregate_event;
ALTER TABLE outbox_events
    ADD CONSTRAINT uq_outbox_aggregate_event_seq UNIQUE (aggregate_type, aggregate_id, event_type, event_sequence);
```

Query landmarks in those adapters

```java
    private static final String FIND_BY_ID_SQL = "SELECT " + COLUMNS + " FROM outbox_events WHERE id = ?";
                FROM outbox_events
```

### consumer_receipts — Group-local replay barrier

[V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql) · [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            INSERT INTO consumer_receipts (
            FROM consumer_receipts
```

### processed_log_projections — Downstream processed-log view

[V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql) · [JdbcProcessedLogProjectionRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcProcessedLogProjectionRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            INSERT INTO processed_log_projections (
            FROM processed_log_projections
```

### detection_rules — Threshold configuration

[V6__init_incident_detection_schema.sql](../../src/main/resources/db/migration/V6__init_incident_detection_schema.sql) · [JdbcDetectionRuleRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionRuleRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            INSERT INTO detection_rules (
            UPDATE detection_rules
```

### detection_observations — Window input samples

[V6__init_incident_detection_schema.sql](../../src/main/resources/db/migration/V6__init_incident_detection_schema.sql) · [JdbcDetectionObservationRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionObservationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            INSERT INTO detection_observations (
            FROM detection_observations
```

### detection_states — Serialized group progression

[V6__init_incident_detection_schema.sql](../../src/main/resources/db/migration/V6__init_incident_detection_schema.sql) · [JdbcDetectionStateRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionStateRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            INSERT INTO detection_states (
            FROM detection_states
```

### detection_candidates — Detected episodes

[V6__init_incident_detection_schema.sql](../../src/main/resources/db/migration/V6__init_incident_detection_schema.sql) · [JdbcDetectionCandidateRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionCandidateRepositoryAdapter.java)

```sql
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
CREATE UNIQUE INDEX uq_detection_candidates_active_episode
    ON detection_candidates (project_id, service_id, environment, rule_id, rule_revision, fingerprint)
    WHERE state = 'ACTIVE';
CREATE INDEX idx_detection_candidates_project_list
    ON detection_candidates (project_id, first_detected_at DESC, id DESC);
CREATE INDEX idx_detection_candidates_project_service_state
    ON detection_candidates (project_id, service_id, state, first_detected_at DESC);
```

Query landmarks in those adapters

```java
            INSERT INTO detection_candidates (
        String sql = "SELECT " + COLUMNS + " FROM detection_candidates WHERE episode_id = ? AND state = 'ACTIVE'";
```

### detection_evidence — Bounded supporting samples

[V6__init_incident_detection_schema.sql](../../src/main/resources/db/migration/V6__init_incident_detection_schema.sql) · [JdbcDetectionEvidenceRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionEvidenceRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                "SELECT COUNT(*) FROM detection_evidence WHERE candidate_id = ?",
                INSERT INTO detection_evidence (
```

### incident_reference_counters — Allocate human identifiers

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
CREATE TABLE incident_reference_counters (
    project_id  UUID   PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    next_number BIGINT NOT NULL DEFAULT 1,
    CONSTRAINT chk_incident_ref_counter_positive CHECK (next_number >= 1)
);
```

Query landmarks in those adapters

```java
                INSERT INTO incident_reference_counters (project_id, next_number)
```

### incidents — Current response aggregate

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java), [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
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
CREATE UNIQUE INDEX uq_incidents_primary_episode
    ON incidents (primary_detection_episode_id)
    WHERE primary_detection_episode_id IS NOT NULL;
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
CREATE INDEX IF NOT EXISTS idx_incidents_project_active_created
    ON incidents (project_id, created_at DESC, severity)
    WHERE status NOT IN ('RESOLVED', 'MERGED');
CREATE INDEX IF NOT EXISTS idx_incidents_project_resolved_at
    ON incidents (project_id, resolved_at DESC)
    WHERE status = 'RESOLVED' AND resolved_at IS NOT NULL;
```

Query landmarks in those adapters

```java
                FROM incidents
                FROM incidents
```

### incident_detection_links — Episode associations

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_detection_links (
                FROM incident_detection_links
```

### incident_assignments — Ownership changes

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_assignments (
                FROM incident_assignments
```

### incident_timeline — Chronological activity

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentTimelineRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentTimelineRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                  INSERT INTO incident_timeline (
                  INSERT INTO incident_timeline (
```

### incident_comments — Responder discussion

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentCommentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentCommentRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_comments (
                FROM incident_comments
```

### incident_evidence — Investigation links

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentEvidenceRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentEvidenceRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_evidence (
                "SELECT COUNT(*) FROM incident_evidence WHERE incident_id = ?",
```

### incident_response_cycles — Intervals across reopenings

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_response_cycles (
                FROM incident_response_cycles
```

### incident_resolutions — Resolution decisions

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_resolutions (
                FROM incident_resolutions
```

### incident_postmortems — Retrospective record

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentPostmortemRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentPostmortemRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                FROM incident_postmortems
                INSERT INTO incident_postmortems (
```

### incident_relationships — Related incident edges

[V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql) · [JdbcIncidentRelationshipRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRelationshipRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_relationships (
                FROM incident_relationships
```

### project_ai_settings — Provider policy per project

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                FROM project_ai_settings
                INSERT INTO project_ai_settings (
```

### investigation_jobs — Pending or claimed work

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
CREATE UNIQUE INDEX uq_investigation_jobs_auto_event
    ON investigation_jobs (incident_id, trigger_event_id, context_revision)
    WHERE trigger_event_id IS NOT NULL;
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
```

Query landmarks in those adapters

```java
                INSERT INTO investigation_jobs (
                "SELECT " + JOB_COLUMNS + " FROM investigation_jobs WHERE id = ? AND project_id = ?",
```

### investigation_attempts — Individual executions

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO investigation_attempts (
                UPDATE investigation_attempts
```

### incident_analyses — Structured conclusions

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO incident_analyses (
                FROM incident_analyses
```

### analysis_evidence — Evidence bindings

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                    INSERT INTO analysis_evidence (
                FROM analysis_evidence
```

### analysis_usage — Model usage accounting

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO analysis_usage (
                FROM analysis_usage
```

### analysis_feedback — Human assessment

[V8__init_ai_analysis_schema.sql](../../src/main/resources/db/migration/V8__init_ai_analysis_schema.sql) · [JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java), [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO analysis_feedback (
                FROM analysis_feedback
```

### project_rag_settings — Retrieval policy

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE project_rag_settings (
    project_id          UUID        PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    rag_enabled         BOOLEAN     NOT NULL DEFAULT TRUE,
    auto_index_incidents BOOLEAN    NOT NULL DEFAULT TRUE,
    default_strategy    VARCHAR(30) NOT NULL DEFAULT 'HYBRID',
    top_k               INTEGER     NOT NULL DEFAULT 5,
    updated_by          UUID        REFERENCES users (id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    updated_at          TIMESTAMPTZ NOT NULL,
    version             BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT chk_project_rag_strategy CHECK (default_strategy IN ('SEMANTIC', 'KEYWORD', 'HYBRID')),
    CONSTRAINT chk_project_rag_top_k CHECK (top_k >= 1 AND top_k <= 20)
);
```

Query landmarks in those adapters

```java
                FROM project_rag_settings WHERE project_id = ?
                INSERT INTO project_rag_settings (
```

### knowledge_documents — Source identity

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_documents (
    id                   UUID         PRIMARY KEY,
    project_id           UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    service_id           UUID         REFERENCES monitored_services (id) ON DELETE SET NULL,
    environment          VARCHAR(30),
    title                VARCHAR(255) NOT NULL,
    description          TEXT,
    document_type        VARCHAR(50)  NOT NULL,
    source_type          VARCHAR(50)  NOT NULL,
    category             VARCHAR(50),
    source_resource_id   VARCHAR(128),
    source_filename      VARCHAR(255),
    content_checksum     VARCHAR(64)  NOT NULL,
    active_version_id    UUID,
    status               VARCHAR(30)  NOT NULL,
    verification_status  VARCHAR(30)  NOT NULL,
    created_by           UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL,
    last_indexed_at      TIMESTAMPTZ,
    deleted_at           TIMESTAMPTZ,
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_knowledge_docs_type CHECK (document_type IN (
        'HISTORICAL_INCIDENT', 'INCIDENT_RESOLUTION', 'POSTMORTEM', 'RUNBOOK',
        'TECHNICAL_DOCUMENT', 'TROUBLESHOOTING_GUIDE', 'MANUAL_KNOWLEDGE'
    )),
    CONSTRAINT chk_knowledge_docs_status CHECK (status IN (
        'PENDING', 'INDEXING', 'INDEXED', 'FAILED', 'STALE', 'DELETED'
    )),
    CONSTRAINT chk_knowledge_docs_verification CHECK (verification_status IN (
        'UNVERIFIED', 'VERIFIED', 'STALE', 'REJECTED'
    ))
);
CREATE UNIQUE INDEX uq_knowledge_docs_project_source
    ON knowledge_documents (project_id, source_type, source_resource_id)
    WHERE source_resource_id IS NOT NULL AND deleted_at IS NULL;
CREATE UNIQUE INDEX uq_knowledge_docs_project_checksum
    ON knowledge_documents (project_id, document_type, content_checksum)
    WHERE deleted_at IS NULL AND source_resource_id IS NULL;
CREATE INDEX idx_knowledge_docs_project_active
    ON knowledge_documents (project_id, status, document_type, updated_at DESC)
    WHERE deleted_at IS NULL;
```

Query landmarks in those adapters

```java
                INSERT INTO knowledge_documents (
                        UPDATE knowledge_documents
```

### knowledge_document_versions — Revision snapshots

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_document_versions (
    id                    UUID         PRIMARY KEY,
    project_id            UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id           UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    revision              INTEGER      NOT NULL,
    content_checksum      VARCHAR(64)  NOT NULL,
    raw_format            VARCHAR(30)  NOT NULL,
    sanitized_content     TEXT         NOT NULL,
    source_metadata       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    embedding_model_key   VARCHAR(200) NOT NULL,
    embedding_dimension   INTEGER      NOT NULL,
    preprocessing_version VARCHAR(50)  NOT NULL,
    status                VARCHAR(30)  NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    indexed_at            TIMESTAMPTZ,
    CONSTRAINT uq_knowledge_doc_version_rev UNIQUE (document_id, revision),
    CONSTRAINT chk_knowledge_doc_ver_status CHECK (status IN (
        'PENDING', 'INDEXING', 'INDEXED', 'FAILED', 'SUPERSEDED', 'DELETED'
    )),
    CONSTRAINT chk_knowledge_doc_ver_dim CHECK (embedding_dimension > 0)
);
```

Query landmarks in those adapters

```java
                INSERT INTO knowledge_document_versions (
                "UPDATE knowledge_document_versions SET status = ?, indexed_at = COALESCE(?, indexed_at) WHERE id = ?",
```

### knowledge_chunks — Searchable passages

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_chunks (
    id                  UUID         PRIMARY KEY,
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id         UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    document_version_id UUID         NOT NULL REFERENCES knowledge_document_versions (id) ON DELETE CASCADE,
    chunk_index         INTEGER      NOT NULL,
    section_heading     VARCHAR(255),
    page_number         INTEGER,
    content             TEXT         NOT NULL,
    content_checksum    VARCHAR(64)  NOT NULL,
    metadata            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    token_count         INTEGER      NOT NULL,
    search_vector       TSVECTOR GENERATED ALWAYS AS (
        to_tsvector('english', coalesce(section_heading, '') || ' ' || content)
    ) STORED,
    created_at          TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_knowledge_chunk_index UNIQUE (document_version_id, chunk_index),
    CONSTRAINT chk_knowledge_chunk_index CHECK (chunk_index >= 0),
    CONSTRAINT chk_knowledge_chunk_tokens CHECK (token_count >= 1)
);
CREATE INDEX idx_knowledge_chunks_project_ver
    ON knowledge_chunks (project_id, document_id, document_version_id);
CREATE INDEX idx_knowledge_chunks_fts
    ON knowledge_chunks USING GIN (search_vector);
```

Query landmarks in those adapters

```java
                            INSERT INTO knowledge_chunks (
                FROM knowledge_chunks
```

### knowledge_embeddings — Passage vectors

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_embeddings (
    chunk_id            UUID         NOT NULL REFERENCES knowledge_chunks (id) ON DELETE CASCADE,
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    embedding_model_key VARCHAR(200) NOT NULL,
    embedding_dimension INTEGER      NOT NULL,
    embedding           VECTOR       NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (chunk_id, embedding_model_key),
    CONSTRAINT chk_knowledge_emb_dim CHECK (embedding_dimension > 0)
);
CREATE INDEX idx_knowledge_embeddings_project_model
    ON knowledge_embeddings (project_id, embedding_model_key, embedding_dimension);
```

Query landmarks in those adapters

```java
                            INSERT INTO knowledge_embeddings (
                FROM knowledge_embeddings e
```

### knowledge_embedding_cache — Reusable embedding results

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_embedding_cache (
    id                    UUID         PRIMARY KEY,
    project_id            UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    content_checksum      VARCHAR(64)  NOT NULL,
    embedding_model_key   VARCHAR(200) NOT NULL,
    embedding_dimension   INTEGER      NOT NULL,
    preprocessing_version VARCHAR(50)  NOT NULL,
    embedding             VECTOR       NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_knowledge_emb_cache UNIQUE (project_id, content_checksum, embedding_model_key, preprocessing_version)
);
```

Query landmarks in those adapters

```java
                        FROM knowledge_embedding_cache
                        INSERT INTO knowledge_embedding_cache (
```

### knowledge_indexing_jobs — Durable indexing queue

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_indexing_jobs (
    id                      UUID         PRIMARY KEY,
    project_id              UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id             UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    document_version_id     UUID         NOT NULL UNIQUE REFERENCES knowledge_document_versions (id) ON DELETE CASCADE,
    trigger_event_id        UUID,
    status                  VARCHAR(30)  NOT NULL,
    attempt_count           INTEGER      NOT NULL DEFAULT 0,
    max_attempts            INTEGER      NOT NULL DEFAULT 3,
    next_attempt_at         TIMESTAMPTZ  NOT NULL,
    claimed_by              VARCHAR(100),
    claim_token             UUID,
    claimed_until           TIMESTAMPTZ,
    total_chunks            INTEGER      NOT NULL DEFAULT 0,
    indexed_chunks          INTEGER      NOT NULL DEFAULT 0,
    failure_code            VARCHAR(100),
    sanitized_error_summary TEXT,
    created_at              TIMESTAMPTZ  NOT NULL,
    started_at              TIMESTAMPTZ,
    completed_at            TIMESTAMPTZ,
    version                 BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_knowledge_job_status CHECK (status IN (
        'QUEUED', 'RUNNING', 'RETRY_SCHEDULED', 'COMPLETED', 'FAILED', 'CANCELLED'
    )),
    CONSTRAINT chk_knowledge_job_attempts CHECK (attempt_count >= 0 AND max_attempts >= 1)
);
CREATE INDEX idx_knowledge_jobs_poll
    ON knowledge_indexing_jobs (status, next_attempt_at ASC, created_at ASC)
    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED');
CREATE INDEX idx_knowledge_jobs_expired_lease
    ON knowledge_indexing_jobs (status, claimed_until ASC)
    WHERE status = 'RUNNING';
```

Query landmarks in those adapters

```java
                INSERT INTO knowledge_indexing_jobs (
                "SELECT " + JOB_COLUMNS + " FROM knowledge_indexing_jobs WHERE project_id = ? AND id = ?",
```

### knowledge_embedding_usage — Embedding consumption

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE knowledge_embedding_usage (
    id              UUID           PRIMARY KEY,
    indexing_job_id UUID           REFERENCES knowledge_indexing_jobs (id) ON DELETE SET NULL,
    project_id      UUID           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    operation_type  VARCHAR(30)    NOT NULL,
    provider        VARCHAR(50)    NOT NULL,
    model_name      VARCHAR(150)   NOT NULL,
    input_tokens    BIGINT,
    estimated_cost  NUMERIC(14, 6),
    currency        VARCHAR(10)    NOT NULL DEFAULT 'USD',
    usage_source    VARCHAR(30)    NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_knowledge_usage_source CHECK (usage_source IN ('PROVIDER_REPORTED', 'ESTIMATED', 'UNAVAILABLE'))
);
CREATE INDEX idx_knowledge_usage_project
    ON knowledge_embedding_usage (project_id, created_at DESC);
```

Query landmarks in those adapters

```java
                        INSERT INTO knowledge_embedding_usage (
                    (SELECT COALESCE(SUM(input_tokens), 0) FROM knowledge_embedding_usage WHERE project_id = ?) AS total_tokens
```

### retrieval_records — Search history

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE retrieval_records (
    id                    UUID        PRIMARY KEY,
    investigation_job_id  UUID        REFERENCES investigation_jobs (id) ON DELETE SET NULL,
    project_id            UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    query_hash            VARCHAR(64) NOT NULL,
    retrieval_strategy    VARCHAR(50) NOT NULL,
    retrieved_chunk_count INTEGER     NOT NULL,
    semantic_hits         INTEGER     NOT NULL DEFAULT 0,
    keyword_hits          INTEGER     NOT NULL DEFAULT 0,
    degraded_mode         BOOLEAN     NOT NULL DEFAULT FALSE,
    retrieval_duration_ms BIGINT      NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_retrieval_records_project
    ON retrieval_records (project_id, created_at DESC);
```

Query landmarks in those adapters

```java
                        INSERT INTO retrieval_records (
                    (SELECT COUNT(*) FROM retrieval_records WHERE project_id = ?) AS total_queries,
```

### retrieval_citations — Search result provenance

[V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql) · [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java), [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```sql
CREATE TABLE retrieval_citations (
    id                  UUID             PRIMARY KEY,
    retrieval_record_id UUID             NOT NULL REFERENCES retrieval_records (id) ON DELETE CASCADE,
    investigation_job_id UUID            REFERENCES investigation_jobs (id) ON DELETE SET NULL,
    project_id          UUID             NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    citation_identifier VARCHAR(30)      NOT NULL,
    document_id         UUID             REFERENCES knowledge_documents (id) ON DELETE SET NULL,
    document_version_id UUID             REFERENCES knowledge_document_versions (id) ON DELETE SET NULL,
    chunk_id            UUID             REFERENCES knowledge_chunks (id) ON DELETE SET NULL,
    source_type         VARCHAR(50)      NOT NULL,
    source_title        VARCHAR(255)     NOT NULL,
    source_resource_id  VARCHAR(128),
    verification_status VARCHAR(30)      NOT NULL,
    section_or_page     VARCHAR(255),
    score               DOUBLE PRECISION,
    sanitized_excerpt   TEXT             NOT NULL,
    created_at          TIMESTAMPTZ      NOT NULL,
    CONSTRAINT uq_retrieval_citation_ident UNIQUE (retrieval_record_id, citation_identifier)
);
CREATE INDEX idx_retrieval_citations_job
    ON retrieval_citations (investigation_job_id, citation_identifier ASC);
```

Query landmarks in those adapters

```java
                SELECT COUNT(*) FROM retrieval_citations
                            INSERT INTO retrieval_citations (
```

### notifications — User inbox

[V10__init_notification_schema.sql](../../src/main/resources/db/migration/V10__init_notification_schema.sql) · [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java), [JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```sql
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
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications (recipient_user_id, created_at DESC)
    WHERE read_status = 'UNREAD';
```

Query landmarks in those adapters

```java
                SELECT COUNT(*) FROM notifications
                INSERT INTO notifications (
```

### notification_preferences — Recipient routing options

[V10__init_notification_schema.sql](../../src/main/resources/db/migration/V10__init_notification_schema.sql) · [JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
            sql = "SELECT * FROM notification_preferences WHERE user_id = :userId AND project_id IS NULL";
            sql = "SELECT * FROM notification_preferences WHERE user_id = :userId AND project_id = :projectId";
```

### project_notification_integrations — Channel settings

[V10__init_notification_schema.sql](../../src/main/resources/db/migration/V10__init_notification_schema.sql) · [JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO project_notification_integrations (
                UPDATE project_notification_integrations
```

### notification_deliveries — Per-destination work

[V10__init_notification_schema.sql](../../src/main/resources/db/migration/V10__init_notification_schema.sql) · [JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO notification_deliveries (
                "SELECT * FROM notification_deliveries WHERE id = :id AND project_id = :projectId",
```

### notification_delivery_attempts — Individual sends

[V10__init_notification_schema.sql](../../src/main/resources/db/migration/V10__init_notification_schema.sql) · [JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```sql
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
```

Query landmarks in those adapters

```java
                INSERT INTO notification_delivery_attempts (
                SELECT * FROM notification_delivery_attempts
```
