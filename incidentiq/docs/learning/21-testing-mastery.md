# 21 testing mastery

[Contents](README.md) · [22 system design interview](22-system-design-interview.md) →

## What counts as evidence

JUnit identifies tests and assertions. Mockito isolates ports. RefreshTokenServiceTest verifies family reuse behavior with mocked collaborators. It cannot establish real lock ordering. IncidentDomainAndStateMachineTest covers valid reopening and invalid transitions. ArchitectureFitnessTest checks compiled boundaries. KafkaMessagingIntegrationTest needs actual broker and database behavior. Check [pom.xml](../../pom.xml) for Surefire, Failsafe and JaCoCo. Line coverage identifies unexecuted code without proving assertion quality.

### Why test transitions without Spring?

[IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java) · Pure domain tests isolate legal moves and invariants. A failed assertion localizes policy regressions quickly.

**Try it** — What does that miss? Write a counterexample before reading the answer key.

### What does a web slice isolate?

[WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java) · Request mapping and security behavior with selected collaborators. It can exercise missing or incorrect credentials cheaply.

**Try it** — When is a mocked principal insufficient? Write a counterexample before reading the answer key.

### What can ArchUnit enforce?

[ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java) · Compiled dependencies can be checked against structural rules. A forbidden import can break a boundary even when behavior tests pass.

**Try it** — What cannot imports prove? Write a counterexample before reading the answer key.

### Why use Testcontainers for replay?

[KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java) · Real broker and database behavior matters to offset and receipt tests. The flow covers publication, duplicates and recovery paths under test configuration.

**Try it** — Does it exercise all business topics? Write a counterexample before reading the answer key.

### Why separate Vitest from Playwright?

[app.test.tsx](../../frontend/src/test/app.test.tsx) · Component tests exercise UI behavior under controlled dependencies. A browser test can additionally cover routing and transport.

**Try it** — How would you detect proxy buffering? Write a counterexample before reading the answer key.

[incidentiq.spec.ts](../../frontend/e2e/incidentiq.spec.ts) defines a browser journey through registration, project and incident screens. [k6](../../performance/k6) contains spike, stress, soak and mixed scripts. A script is a workload definition. Latency and failure conclusions require recorded executions. Compare [failure-recovery-results.md](../../docs/testing/failure-recovery-results.md) with [15-production-readiness-report.md](../../docs/production-readiness/15-production-readiness-report.md) before discussing historical claims. No tests were rerun for these notes.

## Regression assignments

- Extend JdbcLogSearchAdapterServiceNameTest with another project using the same display name.
- Extend RagKeywordEscapingTest with literal underscore and backslash cases.
- In an isolated PostgreSQL test, race two incident creations for one episode and count both incidents and timeline entries.
- Inject broker rejection and a process stop after acknowledgment in separate runs. Compare FAILED rows to recoverable claims.
- Compare direct API and proxied SSE with timed events. Avoid substituting a mock transport.

## Test source map
- [IncidentIqApplicationTests](../../src/test/java/com/incidentiq/IncidentIqApplicationTests.java) — contextLoads
- [KafkaTestcontainersConfiguration](../../src/test/java/com/incidentiq/KafkaTestcontainersConfiguration.java) — inspect declarations or supporting configuration
- [PostgresTestcontainersConfiguration](../../src/test/java/com/incidentiq/PostgresTestcontainersConfiguration.java) — inspect declarations or supporting configuration
- [RedisTestcontainersConfiguration](../../src/test/java/com/incidentiq/RedisTestcontainersConfiguration.java) — inspect declarations or supporting configuration
- [TestIncidentIqApplication](../../src/test/java/com/incidentiq/TestIncidentIqApplication.java) — main
- [TestcontainersConfiguration](../../src/test/java/com/incidentiq/TestcontainersConfiguration.java) — inspect declarations or supporting configuration
- [AiAnalysisPostgresKafkaIntegrationTest](../../src/test/java/com/incidentiq/analysis/AiAnalysisPostgresKafkaIntegrationTest.java) — endToEndAiInvestigationLifecycleWithPostgresAndKafka, awaitUntil
- [AnalysisDomainAndValidationTest](../../src/test/java/com/incidentiq/analysis/AnalysisDomainAndValidationTest.java) — investigationJobLifecycleTransitions, contextSanitizerRedactsSecretsAndEscapesTags, contextEvidenceSelectorCompressesAndAssignsIds, tokenBudgetManagerAppliesDeterministicTruncation
- [AnalysisUseCasesAndEvaluationTest](../../src/test/java/com/incidentiq/analysis/AnalysisUseCasesAndEvaluationTest.java) — schedulingPolicyAndManualControls, executionRepairRetryAndStaleLeaseProtection, feedbackValidationAndToolQueries, deterministicAiEvaluationBenchmark20Scenarios
- [AnalysisWebSecuritySliceTest](../../src/test/java/com/incidentiq/analysis/AnalysisWebSecuritySliceTest.java) — enforcesJwtSecurityAndRbacAcrossAnalysisAndAiEndpoints
- [IncidentInvestigationToolsTest](../../src/test/java/com/incidentiq/analysis/IncidentInvestigationToolsTest.java) — bindsScopedProjectAndIncidentIdsAndEnforcesMaxToolCallCap
- [OpenApiSpecExportTest](../../src/test/java/com/incidentiq/api/OpenApiSpecExportTest.java) — generatesCompleteOpenApiSpecificationAndExportsToDocs
- [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java) — inspect declarations or supporting configuration
- [ResourceAuditServiceTest](../../src/test/java/com/incidentiq/audit/ResourceAuditServiceTest.java) — stripsSensitiveKeysAndCapturesCorrelationIdAndBoundsQueries
- [AuthPostgresIntegrationTest](../../src/test/java/com/incidentiq/auth/AuthPostgresIntegrationTest.java) — fullAuthLifecycleRotationReplayDetectionPasswordChangeAndRbac, concurrentRefreshRequestsAllowOnlySingleSuccessorAndRevokeFamily, adminEndpointAccessibleOnlyToAdminAndSqlInjectionInputSafelyHandled
- [LoginServiceTest](../../src/test/java/com/incidentiq/auth/LoginServiceTest.java) — authenticatesActiveUserIssuesTokensAndHashesRefreshToken, unknownUserAndWrongPasswordReturnIdenticalGenericError, disabledAndLockedAccountsAreRejectedAfterPasswordVerification
- [LogoutAndChangePasswordServiceTest](../../src/test/java/com/incidentiq/auth/LogoutAndChangePasswordServiceTest.java) — logoutRevokesOwnTokenFamilyAndRejectsCrossUserRevocation, changePasswordVerifiesCurrentPasswordAndRevokesAllRefreshTokens, changePasswordRejectsIncorrectCurrentPassword
- [RefreshTokenServiceTest](../../src/test/java/com/incidentiq/auth/RefreshTokenServiceTest.java) — rotatesRefreshTokenAndPreservesFamilyAbsoluteExpiration, detectsReuseOfConsumedTokenAndRevokesEntireFamily, rejectsExpiredRefreshToken
- [RegisterUserServiceTest](../../src/test/java/com/incidentiq/auth/RegisterUserServiceTest.java) — registersUserWithNormalizedEmailDefaultUserRoleAndAudit, rejectsDuplicateEmailWithoutCreatingUser, rejectsWeakPassword
- [PasswordPolicyValidatorTest](../../src/test/java/com/incidentiq/common/PasswordPolicyValidatorTest.java) — acceptsLongPassphraseWithoutArbitraryCompositionRules, rejectsTooShortOrBlankPasswords, rejectsCommonWeakAndRepeatedPasswords, rejectsPasswordsContainingEmailLocalPart
- [DashboardAggregationServiceTest](../../src/test/java/com/incidentiq/dashboard/DashboardAggregationServiceTest.java) — computesOverviewAndAiSummaryWithProjectRbacAndRoundedErrorRate
- [DetectionAlgorithmAndFingerprintTest](../../src/test/java/com/incidentiq/detection/DetectionAlgorithmAndFingerprintTest.java) — slidingWindowEnforcesHalfOpenBoundariesExpirationAndRequestDeduplication, errorCountRateLatencyAndCriticalStrategiesEvaluateAccurately, fingerprintsNormalizeVolatileIdentifiersWithoutMergingDistinctErrors, enforcesRuleValidationRegistryDuplicatesAndEscalation
- [DetectionPipelineRecoveryAndSimulationTest](../../src/test/java/com/incidentiq/detection/DetectionPipelineRecoveryAndSimulationTest.java) — createsCandidateOnThresholdUpdatesActiveEpisodeWithoutDuplicateEventAndHandlesDuplicatesAndLateEvents, recoveryRequiresMeasuredHealthyActivityAndSustainedDuration, simulationEvaluatesHistoricalLogsWithoutMutatingLiveStateOrPublishingEvents
- [DetectionWebSecuritySliceTest](../../src/test/java/com/incidentiq/detection/DetectionWebSecuritySliceTest.java) — enforcesJwtSecurityRbacAndErrorMappingOnDetectionApis
- [IncidentDetectionIntegrationTest](../../src/test/java/com/incidentiq/detection/IncidentDetectionIntegrationTest.java) — fullEndToEndRuleBasedDetectionStrategiesDeduplicationSimulationAndEventEmission, ingestLog, awaitCondition, addMember
- [IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java) — supportsValidLifecycleTransitionsAndReopeningWhilePreservingOriginalSeverity, rejectsInvalidStateTransitionsAssignmentSeverityAndMergeInvariants, sanitizesXssAndSecretsGeneratesDeterministicTitlesAndProtectsPostmortemFinalization
- [IncidentLifecyclePostgresKafkaIntegrationTest](../../src/test/java/com/incidentiq/incident/IncidentLifecyclePostgresKafkaIntegrationTest.java) — fullPipelineAutoCreatesIncidentEnforcesRbacDeduplicatesAndPreservesLifecycleHistory, awaitCondition, addMember
- [IncidentUseCasesAndCollaborationTest](../../src/test/java/com/incidentiq/incident/IncidentUseCasesAndCollaborationTest.java) — automaticCreationEnforcesKafkaReceiptAndEpisodeDeduplicationAndRecoveryDoesNotResolve, enforcesManualIdempotencyAssignmentRbacConcurrencyAndResolutionReopenCycles, enforcesEvidenceIsolationMergeValidationAndAiContextBoundary, validatesStatisticsReportingBoundsAndNullEmptySampleAverages
- [IncidentWebSecuritySliceTest](../../src/test/java/com/incidentiq/incident/IncidentWebSecuritySliceTest.java) — enforcesJwtSecurityRbacAndProblemDetailsOnIncidentEndpoints
- [IngestionWebSecuritySliceTest](../../src/test/java/com/incidentiq/ingestion/IngestionWebSecuritySliceTest.java) — rejectsMissingAndInvalidApiKeyAndTracksAuthFailuresMetric, enforcesStrictIsolationBetweenHumanJwtAndServiceApiKeyChains, ingestsSingleBatchConflictAndRateLimitWithProperStatusCodes, rejectsOversizedIngestionPayloadBeforeJacksonDeserialization
- [JdbcLogSearchAdapterServiceNameTest](../../src/test/java/com/incidentiq/ingestion/JdbcLogSearchAdapterServiceNameTest.java) — searchAndDetailQueriesJoinMonitoredServicesForServiceName
- [LogIngestionAndQueryServiceTest](../../src/test/java/com/incidentiq/ingestion/LogIngestionAndQueryServiceTest.java) — ingestSingleHandlesNewDuplicateAndConflictOutcomes, ingestBatchSupportsPartialAcceptanceDuplicatesAndConflicts, ingestBatchRejectsOversizedBatchWithoutPersisting, rateLimiterEnforcesRequestAndConcurrencyQuotasPerServiceId
- [LogIngestionPostgresIntegrationTest](../../src/test/java/com/incidentiq/ingestion/LogIngestionPostgresIntegrationTest.java) — endToEndIngestionDeduplicationSanitizationConcurrencyQueryIsolationAndRetention
- [LogValidationNormalizationSanitizationTest](../../src/test/java/com/incidentiq/ingestion/LogValidationNormalizationSanitizationTest.java) — createsNormalizedLogAndMapsWarningAliasAndStripsReservedAttributes, rejectsInvalidLogLevelsBlankMessagesAndInvalidEventIds, rejectsFutureAndTooOldTimestampsAndMalformedTraceIds, enforcesAttributeDepthCountAndFiniteNumberConstraints
- [AdminReplayWebSecuritySliceTest](../../src/test/java/com/incidentiq/messaging/AdminReplayWebSecuritySliceTest.java) — enforcesAdminAuthorizationOnEventReplayEndpoint
- [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java) — fullOutboxKafkaConsumerIdempotencyConcurrencyDltAndReplayFlow, awaitCondition
- [MessagingDomainAndCodecTest](../../src/test/java/com/incidentiq/messaging/MessagingDomainAndCodecTest.java) — buildsAndSerializesBoundedEnvelopeWithoutPolymorphicMetadata, rejectsInvalidEnvelopesUnsupportedSchemasAndMalformedJson, enforcesOutboxStateTransitionsExponentialBackoffAndErrorSanitization, eventHandlerRegistryResolvesSupportedSchemaAndRejectsAmbiguityOrUnknown
- [OutboxPublisherAndEventProcessingTest](../../src/test/java/com/incidentiq/messaging/OutboxPublisherAndEventProcessingTest.java) — enqueueServiceCreatesPartitionedPendingOutboxEvents, outboxCoordinatorPublishesSchedulesRetriesHandlesExhaustionAndFencing, consumerServiceProcessesOnceSkipsDuplicatesAndRejectsInvalidPayloads, replayServiceValidatesLimitsChecksReceiptsPreservesEventIdAndAudits
- [MonitoringLoggingAndSloTest](../../src/test/java/com/incidentiq/monitoring/MonitoringLoggingAndSloTest.java) — clearMdc, structuredJsonEncoderSanitizesSecretsCrlfAndPreservesMdcFields, mdcTaskDecoratorPropagatesAndCleansUpContextAcrossThreads, sloFilterAndErrorBudgetTrackServerFailuresSeparatelyFromClientErrors
- [NotificationAndDashboardWebSecuritySliceTest](../../src/test/java/com/incidentiq/notification/NotificationAndDashboardWebSecuritySliceTest.java) — enforcesAuthRbacMaskingAndSseSecurity
- [NotificationDashboardSsePostgresKafkaIntegrationTest](../../src/test/java/com/incidentiq/notification/NotificationDashboardSsePostgresKafkaIntegrationTest.java) — cleanDb, endToEndNotificationWebhookAndDashboard, awaitUntil
- [NotificationDomainAndRoutingTest](../../src/test/java/com/incidentiq/notification/NotificationDomainAndRoutingTest.java) — quietHoursHandlesSameDayAndMidnightCrossingWithCriticalBypass, ssrfValidatorHmacSigningAndHtmlCrlfSanitizationEnforced, routingDeduplicationQuietHoursRetryAndSseBroadcast, emailSmtpChannelDeliversValidMimeOverLocalSocket
- [ProjectAndServicePostgresIntegrationTest](../../src/test/java/com/incidentiq/project/ProjectAndServicePostgresIntegrationTest.java) — fullProjectMembershipRbacServiceLifecycleCredentialVerificationAndAuditFlow, concurrentLastOwnerRemovalAndConcurrentCredentialRotationPreserveInvariants, addMember
- [ProjectAndServiceWebSecurityTest](../../src/test/java/com/incidentiq/project/ProjectAndServiceWebSecurityTest.java) — unauthenticatedAndServiceApiKeyCallsCannotAccessManagementApis, createProjectReturns201WithLocationHeader, credentialResponsesSetNoStoreAndErrorsReturnProblemDetails
- [ProjectDomainAndAuthorizationTest](../../src/test/java/com/incidentiq/project/ProjectDomainAndAuthorizationTest.java) — slugGenerationAndLifecycleTransitionsEnforceInvariants, permissionMatrixMatchesSpecification, authorizationServiceConcealsNonMembersWith404AndAuditsInsufficientRole403
- [ProjectLifecycleAndMembershipServiceTest](../../src/test/java/com/incidentiq/project/ProjectLifecycleAndMembershipServiceTest.java) — createProjectAssignsCreatorAsOwnerAndPublishesEvent, createProjectRejectsDuplicateSlug, preventsDuplicateMemberFinalOwnerRemovalAndFinalOwnerDemotion, ownershipTransferAtomicallySwapsRoles
- [RagDomainChunkingAndRankingTest](../../src/test/java/com/incidentiq/rag/RagDomainChunkingAndRankingTest.java) — documentSanitizerRedactsAndPreservesHeadings, safeDocumentParserEnforcesSecurityGuards, headingAwareChunkerProducesBoundedOrderedChunks, rrfRerankerAndEvaluationMetrics
- [RagKeywordEscapingTest](../../src/test/java/com/incidentiq/rag/RagKeywordEscapingTest.java) — keywordSearchEscapesSqlLikeWildcardsAndAppendsEscapeClause
- [RagPgvectorKafkaIntegrationTest](../../src/test/java/com/incidentiq/rag/RagPgvectorKafkaIntegrationTest.java) — endToEndRagLifecycleWithPgvectorAndKafka, awaitUntil
- [RagUseCasesAndEvaluationTest](../../src/test/java/com/incidentiq/rag/RagUseCasesAndEvaluationTest.java) — documentVersioningCachingAndHistoricalIncidentLifecycle, deterministicRagEvaluationSuite20Scenarios, commit, rollback
- [RagWebSecuritySliceTest](../../src/test/java/com/incidentiq/rag/RagWebSecuritySliceTest.java) — enforcesJwtSecurityAndRbacOnKnowledgeEndpoints
- [ReliabilityCacheAndRateLimitTest](../../src/test/java/com/incidentiq/reliability/ReliabilityCacheAndRateLimitTest.java) — cacheKeyBuilderEnforcesProjectScopingDeterminismAndLengthBounds, cacheAsideServesHitsEvictsAndFallsBackOnRedisFailure, rateLimiterEnforcesCategoryFallbackPoliciesWhenRedisFails, rateLimiterExecutesLuaTokenBucketWhenRedisHealthy
- [ReliabilityRedisPostgresKafkaIntegrationTest](../../src/test/java/com/incidentiq/reliability/ReliabilityRedisPostgresKafkaIntegrationTest.java) — exercisesRealRedisCacheRateLimiterLockAndPubSub
- [ReliabilityWebSecuritySliceTest](../../src/test/java/com/incidentiq/reliability/ReliabilityWebSecuritySliceTest.java) — returns429WithProblemJsonAndRetryAfterWhenRateLimited, returns503WhenBackpressureShedsNonCriticalWorkloadOrRedisFailClosed
- [ResilienceCircuitBreakerBackpressureTest](../../src/test/java/com/incidentiq/reliability/ResilienceCircuitBreakerBackpressureTest.java) — circuitBreakerTransitionsClosedToOpenToHalfOpenToClosed, backpressureShedsNonCriticalUnderElevatedAndProtectsCriticalReadsUnderCritical, hysteresisCalculationAndGracefulShutdownWorkCleanly
- [ResilienceExecutorShutdownTest](../../src/test/java/com/incidentiq/reliability/ResilienceExecutorShutdownTest.java) — resilienceGuardsShutdownExecutorsCleanlyOnDestroy
- [InMemoryAuthRateLimiterTest](../../src/test/java/com/incidentiq/security/InMemoryAuthRateLimiterTest.java) — enforcesFailedLoginLimitAndResetsAfterWindowExpiry, advance
- [JwtTokenAndAuthorizationTest](../../src/test/java/com/incidentiq/security/JwtTokenAndAuthorizationTest.java) — issuesAndValidatesRs256JwtAndConvertsRoles, rejectsTamperedExpiredWrongIssuerAndWrongAudienceTokens, failsFastWhenKeysAreMissingAndEphemeralKeysAreDisabled
- [ProductionConfigurationValidatorTest](../../src/test/java/com/incidentiq/security/ProductionConfigurationValidatorTest.java) — rejectsMissingOrInsecureProductionSecretsAndAllowsValidProdConfig
- [WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java) — registrationIgnoresPrivilegeEscalationPayloadAndReturnsCreated, loginSetsNoStoreCacheHeaders, protectedEndpointsRejectUnauthenticatedAndInvalidTokensWithProblemDetail, rbacBlocksUserFromAdminEndpointAndAllowsAdmin
- [ServiceLifecycleAndCredentialTest](../../src/test/java/com/incidentiq/service/ServiceLifecycleAndCredentialTest.java) — registersServiceAcrossEnvironmentsAndRejectsDuplicatesOrArchivedProject, enforcesValidServiceStatusTransitions, generatesHashesRotatesRevokesAndVerifiesServiceCredentials
- [UserDomainTest](../../src/test/java/com/incidentiq/user/UserDomainTest.java) — emailNormalizesWhitespaceAndCase, invalidEmailIsRejected, registeredUserReceivesOnlyDefaultUserRoleAndActiveStatus, disabledAndLockedUsersCannotAuthenticate
- [UserManagementServiceTest](../../src/test/java/com/incidentiq/user/UserManagementServiceTest.java) — returnsCurrentUserProfileAndEnforcesPaginationBoundsAndIdentityLookup
- [UserPersistenceIntegrationTest](../../src/test/java/com/incidentiq/user/UserPersistenceIntegrationTest.java) — flywaySeedsRolesAndEnforcesUniqueEmailConstraint
