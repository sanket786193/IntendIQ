# IncidentIQ Database Design (Planned)

> [!NOTE]
> No tables or Flyway SQL migrations exist in Phase 1. `src/main/resources/db/migration/` is prepared for Flyway migrations beginning in Phase 2.

---

## 1. Persistence & Migration Principles

- **Database Engine**: PostgreSQL (configured in `compose.yml` for local dev with `postgres:16-alpine`; planned pgvector extension for `rag` embeddings).
- **Schema Versioning**: All schema changes are managed exclusively via **Flyway** (`V1__...`, `V2__...`) under `src/main/resources/db/migration/`.
- **Hibernate Setting**: `spring.jpa.hibernate.ddl-auto: validate` ensures JPA mappings strictly match Flyway-managed schemas.
- **Module Schema Ownership**: Each business module owns its own tables (logical schemas or table prefixes) and **never** creates JPA `@ManyToOne` / `@OneToMany` object joins across module boundaries—external modules are referenced by raw UUID/ID columns only.

---

## 2. Planned Logical Data Ownership

```mermaid
erDiagram
    USERS ||--o{ PROJECT_MEMBERS : "user_id (logical ref)"
    PROJECTS ||--o{ PROJECT_MEMBERS : "project_id"
    PROJECTS ||--o{ MONITORED_SERVICES : "project_id (logical ref)"
    MONITORED_SERVICES ||--o{ DETECTION_RULES : "service_id (logical ref)"
    MONITORED_SERVICES ||--o{ INCIDENTS : "service_id (logical ref)"
    INCIDENTS ||--o{ INCIDENT_TIMELINE : "incident_id"
    INCIDENTS ||--o{ ROOT_CAUSE_ANALYSES : "incident_id (logical ref)"
    KNOWLEDGE_DOCUMENTS ||--o{ KNOWLEDGE_EMBEDDINGS : "document_id"
```

| Module | Planned Tables / Storage | Notes |
|---|---|---|
| `user` | `users` | Account identity, profile metadata, status |
| `auth` | `refresh_tokens` | Token rotation, revocation, expiration |
| `project` | `projects`, `project_members` | Workspace boundaries and role assignments |
| `service` | `monitored_services`, `service_api_keys` | Registered services and hashed ingestion keys |
| `ingestion` | `ingested_events` (or buffered stream) | Normalized log/event payloads |
| `detection` | `detection_rules`, `correlation_windows` | Rule definitions; Redis planned for sliding-window dedup |
| `incident` | `incidents`, `incident_timeline` | Core incident aggregate and state transitions |
| `analysis` | `root_cause_analyses` | AI RCA outputs, confidence scores, remediation steps |
| `rag` | `knowledge_documents`, `knowledge_embeddings` | Runbooks/postmortems + pgvector `vector` column |
| `messaging` | `outbox_events` | Transactional Outbox table for Kafka reliability |
| `notification` | `notification_channels`, `notification_deliveries` | Routing config and delivery audit |
| `audit` | `audit_logs` | Append-only activity log |
