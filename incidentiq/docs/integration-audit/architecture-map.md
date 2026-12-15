# IncidentIQ Cross-Stack Architecture & Dependency Map

- **Audit Commit**: `480e536`
- **Verification Scope**: Complete source inspection across React 18 / TypeScript frontend (`frontend/src/`), Spring Boot 4.2.0 / Java 21 backend (`src/main/java/com/incidentiq/`), Flyway migrations (`V1`–`V11`), Kafka outbox/consumer topology, Redis caching/rate-limiting/fan-out, Spring AI / pgvector adapters, and Docker/Nginx edge routing.
- **Architectural Enforcement**: `ArchitectureFitnessTest` (`35/35` ArchUnit checks passing, zero cyclic package dependencies).

---

## 1. End-to-End Runtime Topology

```mermaid
flowchart LR
    Browser["React 18 + Vite SPA<br/>(nginx / :5173 dev)"] -->|HTTPS /api/**| Nginx["Nginx Edge Proxy<br/>(proxy_buffering off for SSE)"]
    ServiceApp["Monitored External Service<br/>(X-IncidentIQ-API-Key)"] -->|POST /api/v1/logs/ingest| Nginx
    Nginx --> FilterChain["Spring Security Dual Chains<br/>@Order(1) API-Key | @Order(2) RS256 JWT"]
    FilterChain --> RateLimit["ApiRateLimitAndBackpressureFilter<br/>(429 Token Bucket / 503 Shedding)"]
    RateLimit --> Controllers["REST Controllers & SSE Controller"]
    Controllers --> UseCases["Application Use Cases<br/>(13 Bounded Modules)"]
    UseCases -->|Transactional Outbox| PG[("PostgreSQL 16 + pgvector<br/>(Flyway V1..V11)")]
    UseCases -->|Cache-Aside / Quota / PubSub| Redis[("Redis 7.4<br/>(optional via redis-enabled)")]
    Outbox["OutboxPublishCoordinator<br/>(SKIP LOCKED + claimToken)"] -->|acks=all| Kafka[("Apache Kafka 3.8 KRaft<br/>v1 Topics + .DLT")]
    Kafka --> Consumers["Idempotent Kafka Consumers<br/>(consumer_receipts PK)"]
    Consumers --> Workers["Bounded Workers:<br/>Detection, AI RCA, RAG Indexing, Notifications"]
    Workers -->|Spring AI / WebClient| LLM["OpenAI / Ollama<br/>(@Profile test: Deterministic Adapters)"]
    Workers -->|SMTP / HTTPS Webhook| ExtNotif["SMTP / Slack / HMAC Webhooks"]
    Workers -->|SSE Fan-Out| SseBroker["SseNotificationBrokerAdapter<br/>(/api/v1/projects/{id}/events/stream)"]
    SseBroker --> Browser
```

---

## 2. Module-to-Infrastructure Dependency Matrix

| Module | Inbound Surfaces | Outbound Persistence | Async / External Dependencies | Cross-Module Boundaries Verified |
|---|---|---|---|---|
| `auth` & `user` | `AuthController`, `UserProfileController`, `AdminUserController` | `users`, `roles`, `user_roles`, `refresh_tokens` (JPA + pessimistic row lock) | Argon2id (`DelegatingPasswordEncoder`), RS256 `NimbusJwtEncoder`/`Decoder`, `AuthAudit` | Isolates `UserPrincipal` / `Jwt` claims from domain entities |
| `project` & `service` | `ProjectController`, `ProjectMembershipController`, `ServiceController`, `ServiceCredentialController` | `projects`, `project_members`, `monitored_services`, `service_credentials`, `resource_audit_logs` | HMAC-SHA256 service key verification (`ServiceApiKeyAuthenticationFilter`) | Public `ProjectAccessPort` & `VerifyServiceCredentialUseCase` |
| `ingestion` | `LogIngestionController` (`@Order(1)`), `LogQueryController` (`@Order(2)`) | `log_events`, `outbox_events` (atomic TX) | `IngestionPayloadSizeFilter`, `DistributedIngestionRateLimiterAdapter` | `environment` derived strictly from authenticated `ServicePrincipal` |
| `messaging` | `AdminEventReplayController` (`ADMIN`) | `outbox_events`, `consumer_receipts`, `processed_log_projections` | `KafkaEventPublisherAdapter` (allowlisted topics, `acks=all`, idempotent producer), `OutboxPublisherLifecycle` | Transactional outbox + consumer receipt idempotency |
| `detection` | `DetectionRuleController`, `DetectionHistoryController`, `KafkaDetectionLogConsumer` | `detection_rules`, `detection_states`, `detection_observations`, `detection_candidates`, `detection_evidence` | Kafka `logs-ingested` -> Outbox `incidents-detected` + recovery scheduler | Persistent sliding-window & recovery evaluation |
| `incident` | `IncidentController`, `IncidentCollaborationController`, `KafkaIncidentDetectedConsumer` | `incidents`, `incident_response_cycles`, `incident_timeline`, `incident_comments`, `incident_evidence`, `incident_resolutions`, `incident_postmortems`, `incident_relationships` | Kafka `incidents-detected` -> Outbox `incidents-created` / `incidents-updated` | `IncidentTransitionPolicy` + optimistic locking `version` (`409 Conflict`) |
| `analysis` | `AnalysisController`, `ProjectAiController`, `KafkaIncidentCreatedAnalysisConsumer`, `KafkaAnalysisRequestedConsumer` | `investigation_jobs`, `investigation_attempts`, `investigation_results`, `analysis_evidence`, `analysis_feedback`, `analysis_token_usage`, `project_ai_settings` | `BoundedInvestigationWorkerScheduler`, `OllamaProviderAdapter` / `OpenAiProviderAdapter`, `ProviderResilienceGuard` (`@Profile("test")` deterministic) | `HistoricalContextPort` -> `RagHistoricalContextAdapter` (`@Primary` when `rag.enabled=true`) |
| `rag` | `KnowledgeController`, `KafkaKnowledgeIndexingConsumer`, `KafkaHistoricalIncidentConsumer` | `knowledge_documents`, `knowledge_document_versions`, `knowledge_chunks` (`tsvector`), `knowledge_embeddings` (`vector`), `knowledge_indexing_jobs`, `retrieval_records`, `retrieval_citations` | `BoundedIndexingWorkerScheduler`, `OllamaEmbeddingAdapter` / `OpenAiEmbeddingAdapter` (`@Profile("test")` deterministic) | Strict `project_id` + `deleted_at IS NULL` + `active_version_id` predicates |
| `notification` | `NotificationController`, `ProjectNotificationController`, `ProjectEventsStreamController`, `KafkaNotificationConsumer` | `notifications`, `notification_preferences`, `project_notification_integrations`, `notification_deliveries`, `notification_delivery_attempts` | `BoundedNotificationDeliveryScheduler`, `EmailNotificationChannelAdapter`, `WebhookNotificationChannelAdapter` (SSRF + HMAC), `SseNotificationBrokerAdapter` | AES-256-GCM encrypted integration URLs/secrets; per-user SSE filtering |
| `dashboard` | `DashboardController` | Read-only SQL rollups (`JdbcDashboardQueryAdapter`) + `IncidentStatisticsResult` | Redis `CacheKeyBuilder.dashboardOverview` (user-scoped 45s TTL) | Read-only queries scoped by `projectId` + `actingUserId` |
| `reliability` & `monitoring` | `ApiRateLimitAndBackpressureFilter`, `/actuator/health/**`, `/actuator/prometheus` | Lua Redis token buckets, Redis cache-aside, Pub/Sub fan-out | OpenTelemetry (`OTEL_EXPORTER_OTLP_ENDPOINT`), Micrometer Prometheus, `GracefulShutdownLifecycle` | Degrades safely or fails closed on Redis quota paths per configuration |

---

## 3. External & Runtime Boundary Assessment

| Boundary | Verified State |
|---|---|
| React SPA <-> Spring Boot MVC | Verified across 96+ endpoints and 10 SSE event shapes; fixes applied for CORS preflight `X-IncidentIQ-API-Key` (`DEF-INT-002`), RFC 9457 `errors` parsing (`DEF-INT-001`), `IngestLogResponse` typing (`DEF-INT-003`), `10MB` multipart limit + `413` mapping (`DEF-INT-004`), and `LogExplorerPage` URL persistence (`DEF-INT-005`). |
| Spring Boot <-> PostgreSQL / Kafka / Redis | Verified SQL schemas (`V1`–`V11`), Spring JDBC/JPA adapters, Kafka topic/header/codec contracts, and Redis key builders by source inspection and MockMvc/unit verification; **live container execution blocked offline (Docker Desktop offline)**. |
| Spring AI <-> OpenAI / Ollama | Verified configuration, `ProviderResilienceGuard`, `AiResponseValidator`, and deterministic test adapters; **live model output & embedding evaluation blocked offline**. |
