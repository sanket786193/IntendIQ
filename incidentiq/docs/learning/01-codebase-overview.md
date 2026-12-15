# 01 codebase overview

[Contents](README.md) · [02 code reading roadmap](02-code-reading-roadmap.md) →

An on-call engineer wants to turn repeated application errors into one actionable case. A developer sends logs under a monitored service. A responder reviews evidence, assigns responsibility and records recovery. A project administrator controls membership, credentials and integrations.

Read the system as three records of truth. An **observation** describes what happened. An **episode** groups evidence that a rule fired. An **incident** records the human response. Repeated logs need not create repeated incidents. A healthy measurement cannot close an investigation by itself.

### [auth](modules/auth.md)

Email and password become a token pair. Login spends an Argon2 check even on a missing account. Refresh locks a hashed token and can revoke the family. Start at [LoginService](../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java) and follow [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java).

### [user](modules/user.md)

Profile and admin requests act on long-lived identities. Follow the conversion between the user domain and persistence before changing account status. Start at [UserManagementService](../../src/main/java/com/incidentiq/user/application/usecase/UserManagementService.java) and follow [UserPersistenceAdapter](../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java).

### [security](modules/security.md)

Route matching chooses machine or human authentication. A validated identity enters the security context. Project authorization still belongs downstream. Start at [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) and follow [ServiceApiKeyAuthenticationFilter](../../src/main/java/com/incidentiq/security/filter/ServiceApiKeyAuthenticationFilter.java).

### [project](modules/project.md)

A user creates or reads a project. Membership and a requested permission determine access. Metadata caching saves reads after authorization. Start at [ProjectLifecycleService](../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java) and follow [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java).

### [service](modules/service.md)

Register a monitored producer and issue a credential. A public identifier locates the verifier. Active service and project checks determine the trusted ingestion scope. Start at [ServiceCredentialService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java) and follow [ServiceCredentialVerificationService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialVerificationService.java).

### [audit](modules/audit.md)

Convert actions, identities and outcomes into durable audit records. Separate sign-in events from project activity so operators can reconstruct a denial. Start at [ResourceAuditService](../../src/main/java/com/incidentiq/audit/application/usecase/ResourceAuditService.java) and follow [RecordAuthAuditService](../../src/main/java/com/incidentiq/audit/application/usecase/RecordAuthAuditService.java).

### [ingestion](modules/ingestion.md)

Raw service events pass quota, validation, normalization and sanitization. New rows produce publication intent. Duplicate submissions get a prior identity. Start at [LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java) and follow [LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java).

### [messaging](modules/messaging.md)

Persist event envelopes, claim a bounded batch, publish and record results. Independent consumers claim receipts before local effects. Start at [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) and follow [EventProcessingService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java).

### [detection](modules/detection.md)

Classify a log for each applicable rule, serialize group state and evaluate a time window. Active episodes collect evidence. Recovery requires sustained health. Start at [DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java) and follow [DetectionRecoveryService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionRecoveryService.java).

### [incident](modules/incident.md)

An episode or manual command becomes an incident. Responders acknowledge, investigate and resolve it. Collaboration adds timeline and postmortem context. Start at [AutomaticIncidentCreationService](../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java) and follow [IncidentLifecycleService](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentLifecycleService.java).

### [analysis](modules/analysis.md)

A claimed investigation gathers bounded evidence and provider output. Validation precedes accepting a structured hypothesis. Human feedback is separate. Start at [InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java) and follow [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java).

### [rag](modules/rag.md)

Documents become versioned chunks and embeddings. Scoped queries return ranked evidence for people or investigation context. Start at [IndexingExecutionService](../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java) and follow [KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java).

### [notification](modules/notification.md)

Route lifecycle input to recipient and channel work. A delivery worker attempts the external effect. In-app records and SSE give users a read path. Start at [NotificationRoutingService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationRoutingService.java) and follow [NotificationDeliveryExecutionService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java).

### [dashboard](modules/dashboard.md)

Authorized users request a time range. Scoped SQL returns overview and trend views. The UI can refetch after a stream interruption. Start at [DashboardAggregationService](../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java) and follow [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java).

### [reliability](modules/reliability.md)

Cross-cutting ports turn a key and cost into admission or a cache key into a typed value. Redis coordinates processes while local fallbacks have narrower scope. Start at [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java) and follow [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java).

### [monitoring](modules/monitoring.md)

Convert request outcomes into service indicators and budget snapshots. A meter is useful only when scraped with consistent labels. Start at [HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java) and follow [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java).

### [common](modules/common.md)

Turn failures into a shared HTTP error representation. This keeps API clients independent of exception classes. Start at [GlobalExceptionHandler](../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java) and follow [ProblemDetailFactory](../../src/main/java/com/incidentiq/common/response/ProblemDetailFactory.java).

### [config](modules/config.md)

Provide request correlation and an injectable time source. Correlation ties logs together. A clock makes expiry boundaries reproducible. Start at [CorrelationIdFilter](../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java) and follow [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java).

## One journey

A React route in [App.tsx](../../frontend/src/App.tsx) calls [endpoints.ts](../../frontend/src/lib/endpoints.ts) through the API client. A machine instead posts directly with an API key. See [04 spring boot mastery](04-spring-boot-mastery.md) for the servlet path. PostgreSQL stores log and outbox intent. A scheduler publishes to Kafka. Independent listeners project logs and run rules. A downstream consumer can open an incident. Later lifecycle fan-out is designed but affected by [F1](findings.md). Jobs separate provider latency from interactive work. Read [18 reliability mastery](18-reliability-mastery.md) for recovery and [20 docker and devops](20-docker-and-devops.md) for the single-host deployment.

Begin with IncidentIqApplication, then SecurityConfig, LogIngestionController, LogIngestionService, JdbcLogEventRepositoryAdapter and OutboxEnqueueService. Continue with [02 code reading roadmap](02-code-reading-roadmap.md).
