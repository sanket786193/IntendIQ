# Phase 13 — Architecture & Code Quality Audit

- **Audit Date**: 2026-12-10
- **Verification Tool**: `ArchitectureFitnessTest` (`com.tngtech.archunit:archunit-junit5:1.4.2`, **35 / 35 rules passing**) + Manual Source Inspection

---

## 1. Documented Architecture vs Actual Source Code

| Claimed Pattern | Independent Verification Result | Nuance / Evidence |
|---|---|---|
| **Modular Monolith (Package-by-Feature)** | **CONFIRMED** | 13 business modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) + `security`, `reliability`, `monitoring`, `common`, `config`. Zero circular dependencies enforced by ArchUnit slices. |
| **Hexagonal Architecture (Ports & Adapters)** | **CONFIRMED** | Each module isolates `domain` (framework-free entities/policies), `application` (`port.in`, `port.out`, services), `infrastructure` (web, persistence, Kafka, AI, Redis), and `api` contracts. All 35 ArchUnit rules enforce inward dependency direction (`controllers -> port.in`, `adapters -> port.out`, zero `domain -> infrastructure`). |
| **Domain-Driven Design (DDD)** | **CONFIRMED (Pragmatic)** | Strong typed IDs (`UserId`, `ProjectId`), aggregate state machines (`Incident` + `IncidentTransitionPolicy`, `DetectionState`, `InvestigationJob`), domain events, and policies. Infrastructure adapters map cleanly to/from domain models. |
| **Event-Driven Architecture** | **CONFIRMED** | Cross-module side effects publish `EventEnvelope` payloads to `outbox_events` inside domain transactions (`OutboxPublishCoordinator` -> Kafka -> Idempotent Consumers via `consumer_receipts` + DLT). |
| **Persistence Choice Correction (`DEF-P13-007`)** | **DOC DRIFT CORRECTED** | Previous Phase 12 docs inaccurately claimed IncidentIQ avoided JPA (`JdbcTemplate`-only). Independent inspection of `pom.xml` (`spring-boot-starter-data-jpa`, Hibernate `ddl-auto: validate` in `prod`) proves IncidentIQ uses a **Spring Data JPA + `NamedParameterJdbcTemplate` hybrid**: JPA `@Entity` repositories handle `user`, `auth`, `project`, `service`, and `audit`, while `NamedParameterJdbcTemplate` handles high-throughput `log_events`, `outbox_events`, `detection_*`, `incidents`, `investigation_jobs`, `knowledge_*` (`pgvector`), `notifications`, and `dashboard`. |
| **Multi-Instance SSE Correction (`DEF-P13-007`)** | **DOC DRIFT CORRECTED** | Previous Phase 12 docs listed Redis Pub/Sub SSE broadcast as missing. Inspection proves [RedisPubSubCrossInstanceBus.java](file:///c:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/reliability/infrastructure/pubsub/RedisPubSubCrossInstanceBus.java) already implements cross-instance Redis Pub/Sub fan-out for `SseNotificationBrokerAdapter` with local fallback. |

---

## 2. Structural & Dependency Audit Findings

- **Controller & Kafka Listener Delegation**: Controllers strictly inject `port.in` use cases; Kafka consumers delegate directly to application services (`EventProcessingService`, `AutomaticIncidentCreationService`, `KnowledgeManagementService`, `InvestigationSchedulingService`, `NotificationRoutingService`). No JDBC SQL or domain transition logic leaked into controllers or listeners.
- **Dependency Injection**: Constructor injection is used consistently across services and adapters (only `@Autowired` annotations used selectively on dual-constructor adapters `AesSecretCipherAdapter`, `SecureServiceCredentialCryptoAdapter`, `ProviderResilienceGuard`, and optional setters on `SseNotificationBrokerAdapter`).
- **Transaction Boundaries**: Long-running remote calls (Kafka, OpenAI/Ollama, embeddings, SMTP/HTTP webhooks) run outside PostgreSQL transactions using `TransactionTemplate` claim/recover/commit phases (`OutboxPublishCoordinator`, `InvestigationExecutionService`, `IndexingExecutionService`, `NotificationDeliveryExecutionService`).
- **Unused Maven Starters in `pom.xml` (`DEF-P13-007`)**:
  1. `spring-boot-starter-websocket` (+ `-test`) — SSE is used instead of WebSockets; zero WebSocket handlers exist.
  2. `spring-boot-starter-security-oauth2-client` (+ `-test`) — JWT resource-server and custom RS256 login endpoints are used; zero OAuth2 social login clients exist.
  3. `spring-ai-starter-mcp-client` — explicitly disabled (`spring.ai.mcp.client.enabled: false` in `application.yml`).
- **Pre-Existing Compiler Deprecation Warnings (4)**:
  - `OpenAiProviderAdapter.java:94` & `OllamaProviderAdapter.java:93`: `ChatClientRequestSpec.toolCallbacks(List<ToolCallback>)`
  - `MessagingKafkaConfig.java:50,85`: `KafkaProperties.buildProducerProperties()` / `buildConsumerProperties()`
- **Thread Pools (`DEF-P13-008`)**:
  - `ProviderResilienceGuard` (`incidentiq-llm-call`) and `EmbeddingResilienceGuard` create bounded fixed daemon thread pools (`Executors.newFixedThreadPool`), lacking explicit `@PreDestroy` / `DisposableBean` `shutdownNow()` hooks (minimal impact because threads are daemons, logged as `P2`).
