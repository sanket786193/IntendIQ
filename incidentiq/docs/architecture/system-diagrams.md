# IncidentIQ — Architecture & System Diagrams

All 24 diagrams below describe the **implemented** IncidentIQ Modular Monolith architecture, database schema (`V1`–`V11`), Kafka event contracts, AI/RAG execution pipelines, reliability controls, CI/CD pipelines, and deployment topology. External runtime targets that are optional or not yet provisioned (such as a live public cloud VM with TLS certificates, or external OpenAI/Slack/SMTP servers) are explicitly labeled **[Optional]** or **[Planned Deployment Target]**.

---

## 1. System Context Diagram

```mermaid
flowchart LR
    Operator["Site Reliability Engineer / Developer (Browser)"]
    ServiceApp["Monitored Microservices / Log Producers (API Key Auth)"]
    Admin["Platform Admin (Optional Global Role)"]

    subgraph IncidentIQ["IncidentIQ Platform (Modular Monolith + React SPA)"]
        Frontend["React 18 + TypeScript SPA"]
        Backend["Spring Boot 4.2 / Java 21 Backend"]
    end

    LLM["AI & Embedding Providers (OpenAI or Ollama - Optional)"]
    NotifyOut["External Delivery Targets (SMTP Email, Slack, Webhooks - Optional)"]
    ObsView["Prometheus / Grafana / Tempo Observability Stack"]

    Operator -->|"HTTPS / REST + SSE"| Frontend
    Admin -->|"HTTPS / REST"| Frontend
    Frontend -->|"/api/v1/** (JWT Bearer)"| Backend
    ServiceApp -->|"POST /api/v1/logs/** (X-IncidentIQ-API-Key)"| Backend
    Backend -->|"Spring AI ChatClient & EmbeddingModel (Sanitized Context)"| LLM
    Backend -->|"SMTP / HTTPS (SSRF-Validated)"| NotifyOut
    ObsView -->|"Scrape /actuator/prometheus & OTLP Traces"| Backend
```

---

## 2. Container Architecture Diagram

```mermaid
flowchart TB
    Client["User Browser"]
    Producer["Service Log Producers"]

    subgraph Edge["Ingress / Reverse Proxy"]
        Nginx["Nginx Reverse Proxy (TLS 1.2/1.3, Security Headers, No SSE Buffering)"]
    end

    subgraph AppTier["Application Tier (Internal Docker Network)"]
        WebUI["Frontend Container (Nginx Serving Vite Static Bundle)"]
        API["Backend Container (Spring Boot 4.2, Java 21, Virtual/Bounded Executors)"]
    end

    subgraph DataTier["State & Messaging Tier (Internal Only, Persistent Volumes)"]
        PG["PostgreSQL 16 + pgvector (Relational + Vector Embeddings)"]
        Kafka["Apache Kafka (KRaft Single-Node in Compose)"]
        Redis["Redis 7 (Cache-Aside + Token-Bucket Rate Limiting)"]
    end

    subgraph OptionalAI["Optional Local Inference Profile"]
        Ollama["Ollama Server (ollama/ollama:0.5.7)"]
    end

    subgraph ObsTier["Observability Profile"]
        OTel["OpenTelemetry Collector"]
        Tempo["Grafana Tempo"]
        Prom["Prometheus"]
        Graf["Grafana Dashboards"]
    end

    Client -->|"HTTPS 443 / HTTP 80"| Nginx
    Producer -->|"HTTPS POST /api/v1/logs"| Nginx
    Nginx -->|"Static Assets / SPA Fallback"| WebUI
    Nginx -->|"/api/** & SSE /api/v1/projects/{id}/events/stream"| API
    API -->|"JDBC + Flyway"| PG
    API -->|"Outbox Producer & Idempotent Consumers"| Kafka
    API -->|"Lettuce + Lua Token Bucket"| Redis
    API -.->|"Optional HTTP"| Ollama
    API -->|"OTLP gRPC/HTTP"| OTel
    OTel --> Tempo
    Prom -->|"Scrape :8080/actuator/prometheus"| API
    Graf --> Prom
    Graf --> Tempo
```

---

## 3. Modular Monolith Component Diagram

```mermaid
flowchart TB
    subgraph Core["Shared Kernel & Cross-Cutting Infrastructure"]
        Common["common (Identifiers, Clock, Audit Views, OpenApiConfig)"]
        Security["security (JWT Filter, Service-Key Auth, Project RBAC, ProductionConfigurationValidator)"]
        Config["config (Executor & Jackson Configuration)"]
        Reliability["reliability (RedisCacheAsideAdapter, RedisTokenBucketRateLimiter, ApiRateLimitAndBackpressureFilter)"]
        Monitoring["monitoring (Micrometer Meters, Health Indicators, Trace Correlation)"]
    end

    subgraph Business["Feature Modules (Package-by-Feature + Hexagonal)"]
        Auth["auth"]
        User["user"]
        Project["project"]
        Service["service"]
        Audit["audit"]
        Ingestion["ingestion"]
        Messaging["messaging (Outbox + Kafka)"]
        Detection["detection"]
        Incident["incident"]
        Analysis["analysis (AI RCA Jobs)"]
        RAG["rag (Chunking + pgvector + Hybrid Search)"]
        Notification["notification (In-App + External + SSE)"]
        Dashboard["dashboard (Operational Metrics & Cache)"]
    end

    Auth --> User
    Project --> User
    Service --> Project
    Audit --> Project
    Ingestion --> Service
    Ingestion --> Messaging
    Detection --> Messaging
    Detection --> Ingestion
    Incident --> Detection
    Incident --> Messaging
    Incident --> Project
    Analysis --> Incident
    Analysis --> RAG
    Analysis --> Messaging
    RAG --> Messaging
    Notification --> Messaging
    Notification --> Incident
    Notification --> Project
    Dashboard --> Incident
    Dashboard --> Analysis
    Dashboard --> Reliability
```

---

## 4. Backend Package Architecture

Every business module follows Hexagonal Architecture (`domain`, `application`, `infrastructure`, and optional `api` contract package) enforced by 35 ArchUnit rules in `ArchitectureFitnessTest`:

```mermaid
flowchart LR
    subgraph Module["com.incidentiq.<feature>"]
        API["api (Public DTOs / Cross-Module Views)"]
        InAdapter["infrastructure.web / kafka.consumer (Inbound Adapters)"]
        InPort["application.port.in (Use Case Interfaces)"]
        AppService["application.usecase / service (@Transactional Services)"]
        Domain["domain.model / service / policy (Framework-Free Domain Logic)"]
        OutPort["application.port.out (Repository & Gateway Ports)"]
        OutAdapter["infrastructure.persistence / ai / kafka.producer / http (Outbound Adapters)"]
    end

    InAdapter --> InPort
    InPort <|.. AppService
    AppService --> Domain
    AppService --> OutPort
    OutPort <|.. OutAdapter
    OutAdapter --> API
```

---

## 5. Module Dependency Diagram

Verified by ArchUnit package-dependency and cycle-freedom rules (`com.incidentiq.<module>`):

```mermaid
flowchart TD
    Auth["auth"] --> User["user"]
    Auth --> Common["common"]
    Auth --> Security["security"]

    Project["project"] --> User
    Project --> Common
    Project --> Security

    Service["service"] --> Project
    Service --> Audit["audit"]

    Ingestion["ingestion"] --> Service
    Ingestion --> Messaging["messaging"]
    Ingestion --> Reliability["reliability"]

    Detection["detection"] --> Messaging
    Detection --> Ingestion
    Detection --> Service

    Incident["incident"] --> Detection
    Incident --> Messaging
    Incident --> Project
    Incident --> Service
    Incident --> Audit

    Analysis["analysis"] --> Incident
    Analysis --> RAG["rag"]
    Analysis --> Messaging
    Analysis --> Ingestion

    RAG["rag"] --> Messaging
    RAG --> Project

    Notification["notification"] --> Messaging
    Notification --> Incident
    Notification --> Project

    Dashboard["dashboard"] --> Incident
    Dashboard --> Analysis
    Dashboard --> Reliability
    Dashboard --> Project
```

---

## 6. Database ER Diagram

Schema managed sequentially by Flyway `V1` through `V11` (PostgreSQL 16 + `pgvector`):

```mermaid
erDiagram
    users ||--o{ user_roles : "has"
    roles ||--o{ user_roles : "assigned"
    users ||--o{ refresh_tokens : "owns"
    users ||--o{ project_members : "belongs_to"
    projects ||--o{ project_members : "contains"
    projects ||--o{ monitored_services : "owns"
    monitored_services ||--o{ service_credentials : "authenticates_with"
    projects ||--o{ log_events : "receives"
    monitored_services ||--o{ log_events : "emits"
    projects ||--o{ detection_rules : "defines"
    detection_rules ||--o{ detection_states : "tracks"
    detection_rules ||--o{ detection_candidates : "triggers"
    projects ||--o{ incidents : "tracks"
    incidents ||--o{ incident_detection_links : "correlates"
    incidents ||--o{ incident_assignments : "assigned"
    incidents ||--o{ incident_timeline : "records"
    incidents ||--o{ incident_comments : "discusses"
    incidents ||--o{ incident_evidence : "attaches"
    incidents ||--o{ incident_resolutions : "resolves_with"
    incidents ||--o{ incident_postmortems : "documents"
    incidents ||--o{ investigation_jobs : "investigates"
    investigation_jobs ||--o{ investigation_attempts : "attempts"
    investigation_jobs ||--o| incident_analyses : "produces"
    investigation_jobs ||--o{ analysis_evidence : "cites"
    incident_analyses ||--o{ analysis_feedback : "rated_by"
    projects ||--o{ knowledge_documents : "stores"
    knowledge_documents ||--o{ knowledge_document_versions : "versions"
    knowledge_document_versions ||--o{ knowledge_chunks : "splits_into"
    knowledge_chunks ||--o| knowledge_embeddings : "embeds"
    projects ||--o{ notifications : "notifies"
    projects ||--o{ notification_deliveries : "dispatches"
    notification_deliveries ||--o{ notification_delivery_attempts : "retries"
```

---

## 7. Authentication Sequence Diagram

```mermaid
sequenceDiagram
    actor User
    participant API as AuthController / AuthenticationService
    participant DB as PostgreSQL (users, refresh_tokens, auth_audit_logs)
    participant JWT as JwtConfig (RSA Key Pair)

    User->>API: POST /api/v1/auth/login (email, password)
    API->>DB: Load user + roles; verify Argon2id hash
    API->>JWT: Mint short-lived RS256 Access JWT
    API->>DB: Persist hashed Refresh Token with family_id & auth_audit_logs
    API-->>User: 200 OK (accessToken, refreshToken, tokenType, expiresInSeconds)

    Note over User,DB: Refresh Rotation + Reuse Detection
    User->>API: POST /api/v1/auth/refresh (refreshToken)
    API->>DB: Lookup SHA-256 token hash in family
    alt Token already rotated/revoked (reuse attack)
        API->>DB: Revoke entire refresh token family + audit log
        API-->>User: 401 Unauthorized
    else Valid unused refresh token
        API->>DB: Mark old token rotated; issue successor token in same family
        API-->>User: 200 OK (new accessToken, new refreshToken)
    end
```

---

## 8. Log Ingestion Sequence Diagram

```mermaid
sequenceDiagram
    participant Producer as Monitored Service
    participant Filter as ServiceKeyAuthenticationFilter + RateLimitFilter
    participant Controller as LogIngestionController
    participant Service as LogIngestionService
    participant PG as PostgreSQL (log_events, outbox_events)

    Producer->>Filter: POST /api/v1/logs/batch (X-IncidentIQ-API-Key, events[])
    Filter->>Filter: Hash X-IncidentIQ-API-Key (HMAC-SHA256) & check Redis token bucket
    Filter->>Controller: Authenticated ServicePrincipal (projectId, serviceId)
    Controller->>Service: ingestBatch(principal, batchRequest)
    Service->>Service: Normalize fields, sanitize strings, compute SHA-256 deduplication key
    Service->>PG: BEGIN TX: INSERT log_events (ON CONFLICT DO NOTHING) + INSERT outbox_events (PENDING)
    PG-->>Service: COMMIT TX
    Service-->>Producer: 202 Accepted (acceptedCount, deduplicatedCount, eventIds)
```

---

## 9. Transactional Outbox Sequence Diagram

```mermaid
sequenceDiagram
    participant UseCase as Domain Use Case (Ingestion / Detection / Incident / Analysis / RAG / Notification)
    participant PG as PostgreSQL (domain tables + outbox_events)
    participant Poller as OutboxPublishCoordinator
    participant Kafka as KafkaEventPublisherAdapter

    UseCase->>PG: Single @Transactional write (business rows + outbox_events status=PENDING)
    PG-->>UseCase: Commit guaranteed atomic

    loop Scheduled Poll (fixedDelay, lease-based)
        Poller->>PG: Claim batch with FOR UPDATE SKIP LOCKED (status=PROCESSING, lease_expires_at)
        PG-->>Poller: Claimed OutboxEvents
        Poller->>Kafka: Send EventEnvelope (key = projectId/partitionKey)
        alt Publish succeeds
            Poller->>PG: Mark status=PUBLISHED, published_at=now
        else Publish fails
            Poller->>PG: Increment attempts; schedule backoff next_attempt_at or mark FAILED
        end
    end
```

---

## 10. Kafka Event Processing Diagram

```mermaid
flowchart LR
    Outbox["outbox_events"] --> Pub["KafkaEventPublisherAdapter"]

    Pub --> T1["incidentiq.logs.ingested"]
    Pub --> T2["incidentiq.incidents.detected"]
    Pub --> T3["incidentiq.incidents.created / updated"]
    Pub --> T4["incidentiq.analysis.requested / completed / failed"]
    Pub --> T5["incidentiq.knowledge.indexing.* / deleted"]
    Pub --> T6["incidentiq.notifications.*"]

    T1 --> C1["KafkaLogIngestedConsumer & KafkaDetectionLogConsumer (consumer_receipts)"]
    C1 -->|"@RetryableTopic / ErrorHandler Exhausted"| D1["incidentiq.logs.ingested.dlt"]

    T2 --> C2["IncidentDetectedConsumer (Idempotent)"]
    C2 -->|"Exhausted"| D2["incidentiq.incidents.detected.dlt"]

    T4 --> C3["AnalysisEventConsumer"]
    C3 -->|"Exhausted"| D3["incidentiq.analysis.requested.dlt"]

    T5 --> C4["KnowledgeIndexingEventConsumer"]
    C4 -->|"Exhausted"| D4["incidentiq.knowledge.indexing.requested.dlt"]

    T6 --> C5["NotificationEventConsumer"]
    C5 -->|"Exhausted"| D5["incidentiq.notifications.requested.dlt"]
```

---

## 11. Incident Detection Algorithm Flowchart

```mermaid
flowchart TD
    Event["LogIngestedEvent (projectId, serviceId, level, fingerprint, occurredAt)"] --> Load["Load Active detection_rules for Project / Service"]
    Load --> Match{"Matches Rule Filter (level / message pattern / tags)?"}
    Match -- "No" --> EndNo["Ignore for this rule"]
    Match -- "Yes" --> Strategy{"Rule Strategy"}
    Strategy -- "ERROR_COUNT / ERROR_RATE / LATENCY_THRESHOLD" --> Obs["Insert detection_observations + prune outside sliding window"]
    Strategy -- "CRITICAL_EVENT" --> StateUpdate["Immediate critical state evaluation in detection_states"]
    Obs --> Eval{"Threshold Met & Cooldown Elapsed?"}
    StateUpdate --> Eval
    Eval -- "No" --> Recovery{"Clean window exceeds recovery_window?"}
    Recovery -- "Yes" --> ResetState["Reset detection_state (Do NOT auto-resolve open incident)"]
    Recovery -- "No" --> EndNo
    Eval -- "Yes" --> Cand["Upsert detection_candidates (fingerprint + time bucket deduplication)"]
    Cand --> OutboxDet["Enqueue IncidentDetectedEvent to outbox_events"]
    OutboxDet --> Correlate["KafkaIncidentDetectedConsumer + AutomaticIncidentCreationService"]
```

---

## 12. Incident Lifecycle State Machine

Implemented in `IncidentLifecycleService`, `IncidentTransitionPolicy`, and `IncidentStatus`:

```mermaid
stateDiagram-v2
    [*] --> OPEN : Detection / Manual Creation
    OPEN --> ACKNOWLEDGED : Acknowledge
    OPEN --> INVESTIGATING : Start Investigation
    OPEN --> RESOLVED : Resolve Directly
    OPEN --> MERGED : Merge Into Target

    ACKNOWLEDGED --> INVESTIGATING : Start Investigation
    ACKNOWLEDGED --> MITIGATED : Mitigate
    ACKNOWLEDGED --> RESOLVED : Resolve
    ACKNOWLEDGED --> MERGED : Merge Into Target

    INVESTIGATING --> MITIGATED : Mitigate
    INVESTIGATING --> RESOLVED : Resolve
    INVESTIGATING --> MERGED : Merge Into Target

    MITIGATED --> INVESTIGATING : Resume Investigation
    MITIGATED --> RESOLVED : Resolve
    MITIGATED --> MERGED : Merge Into Target

    RESOLVED --> OPEN : Explicit Reopen (preserves resolution history)
    MERGED --> [*] : Terminal State
```

---

## 13. AI Investigation Architecture

```mermaid
flowchart TB
    Trigger["User / IncidentCreation -> Request Investigation"] --> JobTable["Create investigation_jobs (QUEUED)"]
    JobTable --> Outbox["Enqueue analysis.requested via Outbox"]
    Outbox --> Scheduler["InvestigationExecutionService (Claim with lease + semaphore cap)"]
    Scheduler --> LockTX["TransactionTemplate: Claim/Recover Lease -> RUNNING"]
    LockTX --> Context["Assemble Sanitized Context (ContextSanitizer + TokenBudgetManager)"]
    Context --> RAG["HistoricalContextPort -> RagHistoricalContextAdapter (Top-K Hybrid Search)"]
    RAG --> Prompt["PromptTemplateService (Explicit Untrusted-Data Boundaries, No Shell/Write Tools)"]
    Prompt --> Provider{"AI Provider (OpenAiProviderAdapter, OllamaProviderAdapter, or DeterministicTestLlmProviderAdapter)"}
    Provider --> Tools["Scoped Read-Only IncidentInvestigationTools (Max Tool Call Cap)"]
    Tools --> Provider
    Provider --> Schema["Parse Structured RCA JSON (Schema + 9-Stage AiResponseValidator)"]
    Schema -->|"Valid citations"| Save["Persist incident_analyses + analysis_evidence -> COMPLETED"]
    Schema -->|"Invalid JSON or fabricated citation"| Retry["Record attempt -> RETRY_SCHEDULED or FAILED"]
```

---

## 14. AI Investigation Job State Machine

Implemented in `InvestigationStatus` and `InvestigationExecutionService`:

```mermaid
stateDiagram-v2
    [*] --> QUEUED : Job Created
    QUEUED --> RUNNING : Worker Claims Lease
    RUNNING --> COMPLETED : Valid Structured RCA & Citations Persisted
    RUNNING --> RETRY_SCHEDULED : Transient Provider/Validation Failure (attempts < max)
    RETRY_SCHEDULED --> RUNNING : Backoff Elapsed / Lease Recovered
    RUNNING --> FAILED : Max Attempts Exceeded or Non-Retryable Error
    QUEUED --> CANCELLED : Cancelled by User
    RETRY_SCHEDULED --> CANCELLED : Cancelled by User
    COMPLETED --> [*]
    FAILED --> [*]
    CANCELLED --> [*]
```

---

## 15. RAG Indexing Pipeline

Implemented in `KnowledgeManagementService` and `IndexingExecutionService`:

```mermaid
flowchart LR
    Upload["Create / Upload Document (Runbook, Postmortem, Incident Resolution)"] --> Meta["Save knowledge_documents + knowledge_document_versions (Transaction)"]
    Meta --> Job["Create knowledge_indexing_jobs (PENDING) + Outbox knowledge.indexing.requested"]
    Job --> Claim["IndexingExecutionService (Lease Recovery + Worker Claim in TransactionTemplate)"]
    Claim --> Chunk["HeadingAwareChunker (Markdown/Paragraph + Token Overlap) -> knowledge_chunks + tsvector"]
    Chunk --> CacheCheck{"Embedding Cache Hit (content_hash + model)?"}
    CacheCheck -- "Hit" --> Reuse["Reuse cached vector in knowledge_embeddings"]
    CacheCheck -- "Miss" --> Embed["EmbeddingProviderPort (OpenAI / Ollama / Test Deterministic)"]
    Embed --> DimCheck["Validate Vector Dimensions"]
    DimCheck --> Persist["Persist knowledge_embeddings (pgvector) + knowledge_embedding_cache"]
    Persist --> Done["Mark Job SUCCEEDED & Document Version INDEXED"]
```

---

## 16. RAG Retrieval Pipeline

Implemented in `KnowledgeRetrievalService` and `JdbcKnowledgeRepositoryAdapter`:

```mermaid
flowchart TB
    Query["Search / Incident Context Query (projectId scoped)"] --> EmbedQ["Generate Query Embedding"]
    EmbedQ --> Vector["pgvector Cosine Similarity Search (project_id = :projectId AND active_version)"]
    Query --> FTS["PostgreSQL Full-Text tsvector Search (project_id = :projectId AND active_version)"]
    Vector --> RRF["Reciprocal Rank Fusion (RRF Score Merge)"]
    FTS --> RRF
    RRF --> Filter["Score Threshold & Citation Access Verification (Exclude deleted/archived docs)"]
    Filter --> Audit["Persist retrieval_records & retrieval_citations"]
    Audit --> Result["Ranked Knowledge Snippets + Document Citations"]
```

---

## 17. Notification Delivery Architecture

```mermaid
flowchart LR
    Events["Kafka Events (IncidentCreated / Updated / AnalysisCompleted)"] --> Mgmt["NotificationManagementService"]
    Mgmt --> Resolve["Resolve Project Members + Filter by Project RBAC + User Preferences"]
    Resolve --> Dedupe["Idempotent Key Check -> notifications (In-App) + notification_deliveries"]
    Mgmt --> SSEPush["Push Live Event to SseNotificationBrokerAdapter"]
    Deliveries["notification_deliveries (PENDING / RETRYING)"] --> Exec["NotificationDeliveryExecutionService (Lease Claim)"]
    Exec --> Ch{"Channel Type"}
    Ch -- "EMAIL" --> SMTP["EmailNotificationChannelAdapter (JavaMailSender)"]
    Ch -- "SLACK" --> Slack["SlackNotificationChannelAdapter (WebhookUrlValidator SSRF Check)"]
    Ch -- "WEBHOOK" --> Hook["WebhookNotificationChannelAdapter (WebhookUrlValidator + Encrypted Secret)"]
    SMTP --> Attempt["Record notification_delivery_attempts + Status"]
    Slack --> Attempt
    Hook --> Attempt
```

---

## 18. SSE Communication Flow

Implemented in `ProjectEventsStreamController`, `SseNotificationBrokerAdapter`, and `RedisPubSubCrossInstanceBus`:

```mermaid
sequenceDiagram
    actor Browser as React Frontend (sseClient.ts)
    participant Auth as SecurityConfig (JWT Bearer)
    participant Ctrl as ProjectEventsStreamController
    participant Broker as SseNotificationBrokerAdapter
    participant PG as Notification / Incident Tables

    Browser->>Auth: GET /api/v1/projects/{projectId}/events/stream (Authorization: Bearer JWT + Last-Event-ID)
    Auth->>Ctrl: Verified Project Member
    Ctrl->>Broker: registerEmitter(projectId, userId, lastEventId)
    Broker-->>Browser: SSE Connected + Backfill/Heartbeat Events
    Note over Broker,Browser: Backend emits incident.created, incident.updated, analysis.completed, notification.created
    Broker-->>Browser: event: notification.created / id: eventId / data: JSON
    Note over Browser: On disconnect, client reconnects with exponential backoff and queries REST API to reconcile missed state
    Browser->>PG: GET /api/v1/projects/{id}/notifications (reconcile state on reconnect)
```

---

## 19. Redis Caching Architecture

Implemented in `RedisCacheAsideAdapter` and `CacheKeyBuilder`:

```mermaid
flowchart LR
    Read["Service Read (Dashboard Stats / Incident List / Project Metadata)"] --> Key["CacheKeyBuilder (project-isolated key + version prefix)"]
    Key --> Get{"Redis GET"}
    Get -- "Hit" --> Deser["Deserialize JSON & Return"]
    Get -- "Miss" --> Lock["Per-Key Stampede Mutex / Single-Flight Guard"]
    Lock --> PG["Query PostgreSQL"]
    PG --> Set["Redis SETEX (Jittered TTL)"]
    Set --> Return["Return Fresh Data"]
    Get -- "Redis Down / Timeout" --> Fallback["Increment redis_fallback_total Metric & Bypass to PostgreSQL"]
    Mutation["Domain Write (Incident / Analysis / Rule Change)"] --> Evict["Project-Scoped Cache Key Eviction / Epoch Bump"]
```

---

## 20. Distributed Rate-Limiting Flow

Implemented in `ApiRateLimitAndBackpressureFilter` and `RedisTokenBucketRateLimiter`:

```mermaid
flowchart TD
    Req["Incoming HTTP Request"] --> Route{"Route Policy Bucket"}
    Route -- "/api/v1/auth/**" --> AuthBucket["Auth Bucket (IP/Key Limit)"]
    Route -- "/api/v1/logs/**" --> IngestBucket["Ingestion Bucket (Service Credential Limit)"]
    Route -- "/api/v1/**/analyses, /analyses/jobs/*" --> AiBucket["AI Endpoint Bucket"]
    Route -- "/api/v1/**/events/stream" --> SseBucket["SSE Stream Bucket"]
    Route -- "Other /api/v1/**" --> GeneralBucket["Project/User API Bucket"]

    AuthBucket --> OutboxCheck{"Ingestion & Outbox Backlog > Critical Threshold?"}
    IngestBucket --> OutboxCheck
    OutboxCheck -- "Yes" --> Reject503["429 / 503 Backpressure + Retry-After Header"]
    OutboxCheck -- "No" --> RedisLua["Redis EVAL Token-Bucket Lua Script"]
    RedisLua -- "Allowed" --> Pass["Set X-RateLimit-Remaining & Proceed"]
    RedisLua -- "Denied" --> Reject429["429 Too Many Requests + Retry-After"]
    RedisLua -- "Redis Unavailable" --> LocalFallback["In-Memory Fallback Bucket (Degraded Mode)"]
```

---

## 21. Observability Architecture

```mermaid
flowchart LR
    App["Spring Boot Backend (Micrometer + Logback Correlation MDC + OTel SDK)"]
    App -->|"/actuator/prometheus (HTTP Metrics, JVM, HikariCP, Kafka Outbox, AI & Cache Counters)"| Prom["Prometheus"]
    App -->|"OTLP Traces (Trace/Span IDs)"| OTel["OpenTelemetry Collector"]
    OTel --> Tempo["Grafana Tempo"]
    Prom -->|"Alerting Rules (incidentiq-alerts.yml)"| PromAlerts["Prometheus Alert Rules"]
    Prom --> Graf["Grafana (Pre-provisioned Dashboards)"]
    Tempo --> Graf
```

---

## 22. CI/CD Pipeline

Implemented in `.github/workflows/ci.yml` and `.github/workflows/release.yml`:

```mermaid
flowchart LR
    PR["Push / Pull Request (main, develop, Incident-Lifecycle-Management)"] --> BackendCI["Job 1: Backend Verify (JDK 21 + Testcontainers -> mvn clean verify + JaCoCo)"]
    PR --> FrontendCI["Job 2: Frontend Verify (Node 22 -> npm ci + typecheck + lint + test + build)"]
    PR --> SecurityCI["Job 3: Dependency & Static Secret Checks"]

    Tag["Git Tag v*.*.* or Manual Dispatch"] --> RelVerify["Release Workflow: Full Verification Gate"]
    RelVerify --> BuildImg["Build & Push Backend + Frontend Docker Images to GHCR (Immutable SHA Tag)"]
    BuildImg --> Trivy["Container Image Scan (Trivy) + SBOM Generation (Syft)"]
    Trivy --> EnvGate["GitHub Environment Approval Gate [Optional Cloud Target]"]
    EnvGate --> DeploySmoke["Deploy + scripts/deployment/smoke-test.sh"]
```

---

## 23. Cloud Deployment Architecture

Reference single-VM portfolio topology documented in `docs/deployment/cloud-deployment-guide.md` (**[Planned Deployment Target — not yet provisioned in cloud]**):

```mermaid
flowchart TB
    Internet["Public Internet (Users & Monitored Agents)"] --> FW["Cloud Firewall (Allow Only 80, 443, SSH 22)"]
    FW --> Nginx["Host Nginx / Container Proxy (TLS via Let's Encrypt)"]

    subgraph VM["Single Cloud VM (Docker Compose - compose.prod.yml)"]
        Nginx --> Frontend["Frontend Static Nginx Container"]
        Nginx --> Backend["IncidentIQ Backend Container"]
        Backend --> PG["PostgreSQL + pgvector (Persistent Volume + Automated pg_dump Backups)"]
        Backend --> Kafka["Kafka KRaft Broker (Persistent Volume)"]
        Backend --> Redis["Redis (Persistent AOF Volume)"]
        Backend -.-> PromGraf["Prometheus + Grafana + OTel + Tempo (Observability Profile)"]
    end

    Backend -.-> ExtAI["External OpenAI API or Separate GPU Ollama Host (Optional)"]
```

---

## 24. Failure Recovery Architecture

```mermaid
flowchart TD
    F1["Kafka Broker Outage"] --> R1["Outbox stays PENDING in PostgreSQL -> No log loss -> Poller resumes with backoff"]
    F2["Redis Unavailable"] --> R2["Cache-Aside bypasses to PostgreSQL + Local in-memory rate-limit fallback"]
    F3["AI / Embedding Provider Down"] --> R3["Circuit Breaker / Backoff -> Job enters RETRY_SCHEDULED -> Lease timeout recovery -> Ingestion unaffected"]
    F4["Worker Crash Mid-Job"] --> R4["lease_expires_at elapses -> Transactional recoverExpiredLeases returns job to QUEUED"]
    F5["Duplicate Kafka Delivery"] --> R5["consumer_receipts unique constraint + idempotent state transitions discard duplicates"]
    F6["Container / Host Restart"] --> R6["Graceful shutdown drains HTTP/Kafka -> Flyway validates schema -> Pollers resume backlog"]
```
