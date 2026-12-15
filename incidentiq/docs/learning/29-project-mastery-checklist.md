# 29 project mastery checklist

[Contents](README.md) · [01 codebase overview](01-codebase-overview.md) →

Repeat each task from memory before marking it complete. Keep a dated screenshot, test result or diagram for each.

- [ ] [auth](modules/auth.md) — explain LoginService and RefreshTokenService. Distinguish a lost response from a stolen token before changing reuse policy.
- [ ] [user](modules/user.md) — explain UserManagementService and UserPersistenceAdapter. Test expiry and revocation independently.
- [ ] [security](modules/security.md) — explain SecurityConfig and ServiceApiKeyAuthenticationFilter. Assert rejection under the first chain even for admins.
- [ ] [project](modules/project.md) — explain ProjectLifecycleService and ProjectAuthorizationService. Add a revocation regression test before increasing TTL.
- [ ] [service](modules/service.md) — explain ServiceCredentialService and ServiceCredentialVerificationService. Measure the overlap policy and test expiry with a fixed clock.
- [ ] [audit](modules/audit.md) — explain ResourceAuditService and RecordAuthAuditService. Verify which records survive rollback and whitelist metadata.
- [ ] [ingestion](modules/ingestion.md) — explain LogIngestionService and LogEventFactory. Compare conflict and retry paths and cap batch bytes.
- [ ] [messaging](modules/messaging.md) — explain OutboxPublishCoordinator and EventProcessingService. Simulate lease expiry and count committed projections.
- [ ] [detection](modules/detection.md) — explain DetectionEngineService and DetectionRecoveryService. Compare silence to healthy traffic and test lateness boundaries.
- [ ] [incident](modules/incident.md) — explain AutomaticIncidentCreationService and IncidentLifecycleService. Race two writers and check response cycles as well as status.
- [ ] [analysis](modules/analysis.md) — explain InvestigationExecutionService and IncidentContextBuilder. Assert rejection and retain attempt diagnostics without raw prompts.
- [ ] [rag](modules/rag.md) — explain IndexingExecutionService and KnowledgeRetrievalService. Test publication against the current revision and recheck filters.
- [ ] [notification](modules/notification.md) — explain NotificationRoutingService and NotificationDeliveryExecutionService. Provide downstream deduplication and reconcile attempts.
- [ ] [dashboard](modules/dashboard.md) — explain DashboardAggregationService and JdbcDashboardQueryAdapter. Compare range endpoints and snapshot boundaries.
- [ ] [reliability](modules/reliability.md) — explain RedisTokenBucketRateLimiter and RedisCacheAsideAdapter. Check each category separately on two JVMs.
- [ ] [monitoring](modules/monitoring.md) — explain HttpSloMetricsFilter and SloErrorBudgetMetrics. Compare local counters to rates over external samples.
- [ ] [common](modules/common.md) — explain GlobalExceptionHandler and ProblemDetailFactory. Assert the serialized body and status with a web slice.
- [ ] [config](modules/config.md) — explain CorrelationIdFilter and ClockConfig. Test context cleanup on an exceptional return.
- [ ] Draw all five crash sequences without promising exactly-once delivery.
- [ ] Demonstrate the distinction between current code, historical test results and a proposed fix.
- [ ] Complete all 30 labs and score 85 or higher in each mock.
- [ ] Present a ten-minute walkthrough and identify one unresolved limitation without prompting.
