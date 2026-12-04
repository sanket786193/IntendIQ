# Authentication Database Schema (Phase 02)

Managed via Flyway migrations:
- [V1__init_auth_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V1__init_auth_schema.sql)
- [V2__seed_global_roles.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V2__seed_global_roles.sql)

---

## Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : "has"
    ROLES ||--o{ USER_ROLES : "assigned_via"
    USERS ||--o{ REFRESH_TOKENS : "owns"
    REFRESH_TOKENS ||--o| REFRESH_TOKENS : "replaced_by"

    USERS {
        uuid id PK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar password_hash
        varchar status
        timestamptz last_login_at
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }

    ROLES {
        uuid id PK
        varchar name UK
        varchar description
    }

    USER_ROLES {
        uuid user_id PK,FK
        uuid role_id PK,FK
        timestamptz assigned_at
    }

    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        uuid family_id
        timestamptz expires_at
        timestamptz created_at
        timestamptz used_at
        timestamptz revoked_at
        uuid replaced_by_token_id FK
    }

    AUTH_AUDIT_LOGS {
        uuid id PK
        uuid user_id
        varchar event_type
        varchar outcome
        varchar correlation_id
        jsonb metadata
        timestamptz created_at
    }
```

---

## Key Constraints & Indexes

- `users`: Unique constraint `uq_users_email`, check constraint `chk_users_status` (`ACTIVE`, `DISABLED`, `LOCKED`), optimistic locking `version`.
- `user_roles`: Composite primary key `(user_id, role_id)` prevents duplicate role assignments; indexed on `role_id`.
- `refresh_tokens`: Unique `token_hash` (SHA-256 only, never raw tokens), indexes on `user_id`, `family_id`, and `expires_at` for fast session revocation and expiration cleanup.
- `auth_audit_logs`: Nullable `user_id`, `JSONB` `metadata`, outcome check constraint (`SUCCESS`, `FAILURE`, `DENIED`), indexes on `user_id`, `event_type`, `correlation_id`, `created_at`.
- **No Seeded Admin Password**: `V2__seed_global_roles.sql` seeds only `USER` and `ADMIN` role definitions.
