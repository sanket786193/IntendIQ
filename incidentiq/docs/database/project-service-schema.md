# Project & Service Database Schema (Phase 03)

Managed via Flyway migration [V3__init_project_and_service_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V3__init_project_and_service_schema.sql).

---

## Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ PROJECT_MEMBERS : "belongs_to"
    PROJECTS ||--o{ PROJECT_MEMBERS : "has"
    PROJECTS ||--o{ MONITORED_SERVICES : "contains"
    MONITORED_SERVICES ||--o{ SERVICE_CREDENTIALS : "authenticates_via"
    SERVICE_CREDENTIALS ||--o| SERVICE_CREDENTIALS : "rotated_from"

    PROJECTS {
        uuid id PK
        varchar name
        varchar slug UK
        text description
        varchar status
        uuid created_by FK
        timestamptz created_at
        timestamptz updated_at
        timestamptz archived_at
        bigint version
    }

    PROJECT_MEMBERS {
        uuid project_id PK,FK
        uuid user_id PK,FK
        varchar role
        uuid assigned_by FK
        timestamptz joined_at
        timestamptz updated_at
    }

    MONITORED_SERVICES {
        uuid id PK
        uuid project_id FK
        varchar name
        varchar slug
        text description
        varchar environment
        varchar technology_stack
        varchar service_version
        varchar status
        uuid created_by FK
        timestamptz created_at
        timestamptz updated_at
        timestamptz archived_at
        bigint version
    }

    SERVICE_CREDENTIALS {
        uuid id PK
        uuid service_id FK
        varchar key_identifier UK
        varchar secret_hash
        varchar display_prefix
        varchar name
        varchar status
        uuid created_by FK
        timestamptz created_at
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz last_used_at
        uuid rotated_from_id FK
    }

    PROJECT_AUDIT_LOGS {
        uuid id PK
        uuid acting_user_id
        uuid project_id
        uuid service_id
        varchar action
        varchar resource_type
        uuid resource_id
        varchar outcome
        varchar correlation_id
        jsonb metadata
        timestamptz created_at
    }
```

---

## Constraints, Indexes & Locking

- **Slug Namespace**: `projects.slug` uses a global unique constraint (`uq_projects_slug`) so URL-friendly slugs remain unambiguous across ownership transfers.
- **Service Uniqueness**: `uq_monitored_services_project_slug_env` enforces `(project_id, slug, environment)` uniqueness.
- **Indexes**: `idx_projects_status`, `idx_project_members_user_id`, `idx_monitored_services_project_env_status`, `uq_service_credentials_key_identifier`, `idx_service_credentials_service_status`, `idx_service_credentials_expires_at`, `idx_project_audit_logs_project_created`, `idx_project_audit_logs_service_id`.
- **Concurrency**: `projects` and `monitored_services` carry `@Version` optimistic locks; owner-changing membership ops lock `projects` with `PESSIMISTIC_WRITE`, and credential rotation locks `service_credentials` with `PESSIMISTIC_WRITE`.
