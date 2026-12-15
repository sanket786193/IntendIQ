# 02 code reading roadmap

[Contents](README.md) · [03 java mastery](03-java-mastery.md) →

Use two passes. First draw the happy path without framework code. Then repeat it with one injected failure and annotate the last durable write.

### 1. [auth](modules/auth.md)

[LoginService](../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java) → [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java) → [RefreshTokenServiceTest](../../src/test/java/com/incidentiq/auth/RefreshTokenServiceTest.java). Two tabs retry the same token. Distinguish a lost response from a stolen token before changing reuse policy.

### 2. [user](modules/user.md)

[UserManagementService](../../src/main/java/com/incidentiq/user/application/usecase/UserManagementService.java) → [UserPersistenceAdapter](../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java) → [UserManagementServiceTest](../../src/test/java/com/incidentiq/user/UserManagementServiceTest.java). A disabled user still holds a signed access token. Test expiry and revocation independently.

### 3. [security](modules/security.md)

[SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) → [ServiceApiKeyAuthenticationFilter](../../src/main/java/com/incidentiq/security/filter/ServiceApiKeyAuthenticationFilter.java) → [WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). A browser token is sent to ingestion. Assert rejection under the first chain even for admins.

### 4. [project](modules/project.md)

[ProjectLifecycleService](../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java) → [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java) → [ProjectLifecycleAndMembershipServiceTest](../../src/test/java/com/incidentiq/project/ProjectLifecycleAndMembershipServiceTest.java). A removed member retries a warm-cache read. Add a revocation regression test before increasing TTL.

### 5. [service](modules/service.md)

[ServiceCredentialService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java) → [ServiceCredentialVerificationService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialVerificationService.java) → [ServiceLifecycleAndCredentialTest](../../src/test/java/com/incidentiq/service/ServiceLifecycleAndCredentialTest.java). A key is rotated during traffic. Measure the overlap policy and test expiry with a fixed clock.

### 6. [audit](modules/audit.md)

[ResourceAuditService](../../src/main/java/com/incidentiq/audit/application/usecase/ResourceAuditService.java) → [RecordAuthAuditService](../../src/main/java/com/incidentiq/audit/application/usecase/RecordAuthAuditService.java) → [ResourceAuditServiceTest](../../src/test/java/com/incidentiq/audit/ResourceAuditServiceTest.java). An outer transaction fails after an audit call. Verify which records survive rollback and whitelist metadata.

### 7. [ingestion](modules/ingestion.md)

[LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java) → [LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java) → [LogIngestionAndQueryServiceTest](../../src/test/java/com/incidentiq/ingestion/LogIngestionAndQueryServiceTest.java). The same source ID carries different content. Compare conflict and retry paths and cap batch bytes.

### 8. [messaging](modules/messaging.md)

[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) → [EventProcessingService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java) → [OutboxPublisherAndEventProcessingTest](../../src/test/java/com/incidentiq/messaging/OutboxPublisherAndEventProcessingTest.java). Kafka accepted a record but the process died. Simulate lease expiry and count committed projections.

### 9. [detection](modules/detection.md)

[DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java) → [DetectionRecoveryService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionRecoveryService.java) → [DetectionPipelineRecoveryAndSimulationTest](../../src/test/java/com/incidentiq/detection/DetectionPipelineRecoveryAndSimulationTest.java). A quiet service stops sending samples. Compare silence to healthy traffic and test lateness boundaries.

### 10. [incident](modules/incident.md)

[AutomaticIncidentCreationService](../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java) → [IncidentLifecycleService](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentLifecycleService.java) → [IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java). Two operators resolve the same version. Race two writers and check response cycles as well as status.

### 11. [analysis](modules/analysis.md)

[InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java) → [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java) → [AnalysisDomainAndValidationTest](../../src/test/java/com/incidentiq/analysis/AnalysisDomainAndValidationTest.java). The provider returns a plausible invented evidence ID. Assert rejection and retain attempt diagnostics without raw prompts.

### 12. [rag](modules/rag.md)

[IndexingExecutionService](../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java) → [KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java) → [RagDomainChunkingAndRankingTest](../../src/test/java/com/incidentiq/rag/RagDomainChunkingAndRankingTest.java). A document changes while its old revision is embedding. Test publication against the current revision and recheck filters.

### 13. [notification](modules/notification.md)

[NotificationRoutingService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationRoutingService.java) → [NotificationDeliveryExecutionService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java) → [NotificationDomainAndRoutingTest](../../src/test/java/com/incidentiq/notification/NotificationDomainAndRoutingTest.java). A remote endpoint accepts and times out. Provide downstream deduplication and reconcile attempts.

### 14. [dashboard](modules/dashboard.md)

[DashboardAggregationService](../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java) → [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java) → [DashboardAggregationServiceTest](../../src/test/java/com/incidentiq/dashboard/DashboardAggregationServiceTest.java). A trend differs from a list during concurrent updates. Compare range endpoints and snapshot boundaries.

### 15. [reliability](modules/reliability.md)

[RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java) → [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java) → [ReliabilityCacheAndRateLimitTest](../../src/test/java/com/incidentiq/reliability/ReliabilityCacheAndRateLimitTest.java). Redis disappears during a burst. Check each category separately on two JVMs.

### 16. [monitoring](modules/monitoring.md)

[HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java) → [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java) → [MonitoringLoggingAndSloTest](../../src/test/java/com/incidentiq/monitoring/MonitoringLoggingAndSloTest.java). An instance restarts mid-window. Compare local counters to rates over external samples.

### 17. [common](modules/common.md)

[GlobalExceptionHandler](../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java) → [ProblemDetailFactory](../../src/main/java/com/incidentiq/common/response/ProblemDetailFactory.java) → [WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). A lower layer includes sensitive details. Assert the serialized body and status with a web slice.

### 18. [config](modules/config.md)

[CorrelationIdFilter](../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java) → [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java) → [MonitoringLoggingAndSloTest](../../src/test/java/com/incidentiq/monitoring/MonitoringLoggingAndSloTest.java). A pooled thread serves a second request. Test context cleanup on an exceptional return.

For each source file identify caller, input trust level, mutation, transaction owner and returned value. Open the linked tests and find the exact assertion. A mock verifies interactions within the setup. Only a real storage-backed test can verify constraint behavior.
