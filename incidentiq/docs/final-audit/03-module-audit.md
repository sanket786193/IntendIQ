# Phase 13 — Module-by-Module Independent Verification Audit

- **Audit Scope**: All 13 domain/application modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) + `security`, `reliability`, `monitoring`, `common`, `config` + React SPA (`frontend/`).
- **Methodology**: Direct source code review of controllers, application services, persistence adapters (`JPA` & `JdbcTemplate`), Flyway DDL (`V1`–`V11`), security slices, and unit tests. Live database/Kafka/Redis integration execution was **BLOCKED** by offline Docker Desktop (`dockerDesktopLinuxEngine` unavailable).

---

## 1. Authentication & Security (`auth`, `user`, `security`)
- **Verified Features**:
  - Registration (`RegisterUserService`), email uniqueness, `PasswordPolicyValidator`, `DelegatingPasswordEncoder` defaulting to `Argon2id` (`16384KB` dev/default, `65536KB` prod) with `BCrypt` compatibility map.
  - Login (`LoginService`) constant-time dummy Argon2 check on unknown users; disabled/locked account enforcement (`User.ensureCanAuthenticate()`).
  - RS256 JWT (`JwtConfig`) with `iss`, `aud` (`AudienceValidator`), and `exp` validation.
  - Refresh token rotation (`RefreshTokenService`) using `FOR UPDATE` row lock + `noRollbackFor` so family-wide reuse revocation persists atomically.
  - Logout family revocation and `ChangePasswordService` verifying current password and calling `refreshTokenRepository.revokeAllForUser(...)`.
  - Fail-closed `SecurityConfig` (`anyRequest().denyAll()`), separated `@Order(1)` API key filter chain (`ServiceApiKeyAuthenticationFilter`), in-memory auth endpoint rate limiting (`InMemoryAuthRateLimiter`), and `ProductionConfigurationValidator` enforcing prod secrets.
- **Limitations / Findings**:
  - **Stateless JWT Window (`P2`)**: Disabling a user blocks login, refresh, password change, invites, assignments, and notification delivery; however, unexpired short-lived (`15m` default) access JWTs remain valid until `exp`. `AdminUserController` exposes `GET /api/v1/admin/users` only (no admin disable mutation endpoint).
  - **DB Integration**: `AuthPostgresIntegrationTest` blocked by offline Docker.

## 2. Project & Service Management (`project`, `service`, `audit`)
- **Verified Features**:
  - Project CRUD, archive/restore, ownership transfer, membership RBAC (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`).
  - Concealment policy in `ProjectAuthorizationService`: missing projects and non-members both throw `ProjectNotFoundException` (`404`) to prevent IDOR project enumeration; insufficient role emits `ResourceAuditAction.PROJECT_ACCESS_DENIED` and returns `403`. Global `ADMIN` does not bypass project membership.
  - Monitored service lifecycle (register, update, disable, enable, archive), one-time `iiq_<env>_<keyId>.<secret>` credential issuance, HMAC-SHA256 verification (`SecureServiceCredentialCryptoAdapter`, fail-fast in `prod` if secret `< 32` chars), rotation, and revocation.
  - `ResourceAuditService` strips `password`, `token`, `apiKey`, `secret`, `authorization` metadata keys before saving `project_audit_logs`.
- **Limitations / Findings**: `ProjectAndServicePostgresIntegrationTest` blocked by offline Docker.

## 3. Log Ingestion (`ingestion`)
- **Verified Features**:
  - Single & batch log ingestion (`/api/v1/logs`, `/api/v1/logs/batch`) via `@Order(1)` `X-IncidentIQ-API-Key` auth.
  - Timestamp bounds checking, payload validation, secret sanitization (`LogSanitizer`), SHA-256/`event_id` deduplication (`ON CONFLICT DO NOTHING`), keyset cursor search (`JdbcLogSearchAdapter`), and retention scheduler (`LogRetentionScheduler`).
  - Atomic transaction writes both `log_events` and `outbox_events`.
- **Phase 13 Remediation (`DEF-P13-003`)**: Fixed `JdbcLogSearchAdapter.search()` and `findByIdAndProjectId()` returning `serviceName = null` by adding `LEFT JOIN monitored_services s ON s.id = l.service_id` (`s.name AS service_name`), plus regression unit test `JdbcLogSearchAdapterServiceNameTest`.
- **Limitations / Findings**: `LogIngestionPostgresIntegrationTest` blocked by offline Docker.

## 4. Kafka & Messaging (`messaging`)
- **Verified Features**:
  - `OutboxEnqueueService`, lease-based `OutboxPublishCoordinator` (`FOR UPDATE SKIP LOCKED` claims in short `TransactionTemplate`, Kafka network I/O outside DB TX, `markPublished`/`scheduleRetry` exponential backoff with jitter, expired lease recovery).
  - `EventProcessingService` Idempotent Consumer pattern: inserts `consumer_receipts` inside the same `@Transactional` boundary before dispatching `EventHandler`, discarding duplicates safely.
  - Non-polymorphic Jackson 3 `JacksonEventEnvelopeCodec`, bounded `EventEnvelopeValidator` (`maxEventBytes`), DLT recoverer (`KafkaDeadLetterRecoverer`), `OutboxAndReceiptRetentionService`, and `ROLE_ADMIN`-restricted `AdminEventReplayController`.
- **Limitations / Findings**: `KafkaMessagingIntegrationTest` and live broker recovery / DLT routing remain `BLOCKED` pending Docker.

## 5. Incident Detection (`detection`)
- **Verified Features**:
  - Four `RuleType` strategies (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`), deterministic error fingerprinting (`ErrorFingerprintGenerator`), sliding-window `DetectionEngineService`, candidate episode deduplication, cooldowns, suppression, clean-window recovery (`DetectionRecoveryService` publishing `DetectionEpisodeRecovered`), dry-run rule simulation, and `DetectionObservationRetentionService`.
  - Cross-module `DetectionHistoryController` (`/{candidateId}`, `/{candidateId}/evidence`) enforces `projectId` ownership.
- **Limitations / Findings**: `IncidentDetectionIntegrationTest` blocked by offline Docker.

## 6. Incident Management (`incident`)
- **Verified Features**:
  - `AutomaticIncidentCreationService` consumes `INCIDENT_DETECTED` idempotently; `IncidentLifecycleService` enforces `IncidentTransitionPolicy` (`OPEN`, `ACKNOWLEDGED`, `INVESTIGATING`, `MITIGATED`, `RESOLVED`, `MERGED`; `RESOLVED -> OPEN` via explicit reopen preserving resolution history).
  - `DetectionEpisodeRecoveryEventListener` records recovery events on open incident timelines without auto-resolving human incidents.
  - Optimistic locking (`version` mismatch -> `409 Conflict`), assignment checks `UserStatus.ACTIVE`, collaboration (`timeline`, `comments`, `evidence`, `merge`, `postmortems`), and MTTD/MTTA/MTTM/MTTR cycle metrics.
- **Limitations / Findings**: `IncidentLifecyclePostgresKafkaIntegrationTest` blocked by offline Docker.

## 7. AI Root Cause Analysis (`analysis`)
- **Verified Features**:
  - `InvestigationSchedulingService` creates durable `investigation_jobs` (`QUEUED`, auto or manual); `InvestigationExecutionService` claims leases inside `TransactionTemplate`, performs remote LLM calls outside DB locks, recovers expired leases transactionally, and supports cancel/retry/feedback/usage budgets.
  - `ContextSanitizer` + `TokenBudgetManager` scrub secrets and bound prompt context; `IncidentInvestigationTools` injects server-bound `projectId`/`incidentId`, allows 6 read-only lookups only, and enforces `maxCalls`.
  - 9-stage `AiResponseValidator` validates schema and rejects fabricated evidence citations; `InsufficientEvidence` supported cleanly; `DeterministicTestLlmProviderAdapter` verifies 20 evaluation scenarios.
- **Limitations / Findings**: `ProviderResilienceGuard` daemon executor lacks `@PreDestroy` shutdown hook (`P2`); live `OpenAiProviderAdapter` and `OllamaProviderAdapter` execution is `IMPLEMENTED_UNVERIFIED` (requires API key / Ollama server); `AiAnalysisPostgresKafkaIntegrationTest` blocked by offline Docker.

## 8. RAG & Knowledge Base (`rag`)
- **Verified Features**:
  - Safe TXT/MD/PDF/DOCX parsing (`SafeDocumentParserAdapter` with XXE features disabled, ZIP entry count/size caps, path-traversal and `.bin` macro rejection, FlateDecode PDF limits).
  - `HeadingAwareChunker` with token overlap, `knowledge_embedding_cache` reuse, `KnowledgeManagementService` document versioning/verification/soft-delete, historical incident lifecycle auto-indexing (`KafkaHistoricalIncidentConsumer`), `KnowledgeRetrievalService` hybrid search (`pgvector` cosine + `tsvector` + Reciprocal Rank Fusion), strict `WHERE project_id = :projectId` + `d.deleted_at IS NULL` + `active_version_id` filtering, and citation provenance persistence.
- **Phase 13 Remediation (`DEF-P13-001`)**: Fixed `JdbcKnowledgeRepositoryAdapter.keywordSearch()` unescaped `ILIKE :likeTerm` wildcards by adding `escapeLike(...)` + `ESCAPE '\'` and regression test `RagKeywordEscapingTest`.
- **Limitations / Findings**: `EmbeddingResilienceGuard` daemon executor lacks `@PreDestroy` (`P2`); live `pgvector` SQL + OpenAI/Ollama embedding execution is `IMPLEMENTED_UNVERIFIED` / `BLOCKED` by offline Docker (`RagPgvectorKafkaIntegrationTest`).

## 9. Notifications & Dashboard (`notification`, `dashboard`)
- **Verified Features**:
  - RBAC-filtered member recipient resolution (`NotificationRoutingService` excludes non-members & inactive users), user/project preferences, quiet hours (`QuietHoursEvaluator`), AES-256-GCM integration secrets (`AesSecretCipherAdapter`, fail-fast in `prod`), SSRF-validated Slack/Webhook targets (`WebhookUrlValidator` blocking loopback/private/metadata IPs & redirects), HMAC signing, SMTP email adapter, and durable delivery retries (`NotificationDeliveryExecutionService`).
  - Authenticated SSE stream (`ProjectEventsStreamController` + `SseNotificationBrokerAdapter` + `RedisPubSubCrossInstanceBus` cross-instance fan-out), connection caps, heartbeats, membership revalidation sweeps.
  - `DashboardAggregationService` computes real operational stats (zero hardcoded stats), backed by cache-aside.
- **Limitations / Findings**: `NotificationDashboardSsePostgresKafkaIntegrationTest` and live Mailpit/SMTP blocked by offline Docker.

## 10. Reliability & Observability (`reliability`, `monitoring`)
- **Verified Features**:
  - Project/user-isolated `RedisCacheAsideAdapter` (per-key stampede lock, jittered TTL, post-commit eviction, graceful PostgreSQL bypass + telemetry on Redis failure).
  - `RedisTokenBucketRateLimiter` Lua token-bucket with in-memory fallback + `ApiRateLimitAndBackpressureFilter` (`/auth`, `/logs`, `/analyses`, `/events/stream` route policies + adaptive outbox hysteresis shedding).
  - `UnifiedCircuitBreakerAdapter`, `GracefulShutdownLifecycle`, `StructuredJsonLogbackEncoder`, `HttpSloMetricsFilter`, `SloErrorBudgetMetrics`, custom health indicators, 9 Prometheus alert rules, `prometheus.prod.yml`, and 12 Grafana dashboards.
- **Limitations / Findings**: Live Redis, Prometheus scraping, OpenTelemetry Collector, Tempo, and Grafana runtime verification `BLOCKED` by offline Docker.
