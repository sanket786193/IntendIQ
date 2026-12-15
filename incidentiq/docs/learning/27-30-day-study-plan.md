# 27 30 day study plan

[Contents](README.md) · [28 mock interviews](28-mock-interviews.md) →

Every day is 120 minutes. Spend 25 reading, 20 tracing, 40 coding, 25 answering aloud and 10 reviewing yesterday’s mistakes. Use [24 practical coding exercises](24-practical-coding-exercises.md) and [23 interview question bank](23-interview-question-bank.md). Days 26–30 include rehearsal. On day 30 present chapter 22 during the tracing block.

## Day 1 · Value equality

Read [UserId](../../src/main/java/com/incidentiq/user/domain/model/UserId.java) and [Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java). Trace generate, of, from.

**Lab** — E01 · Parse two textual UUIDs into typed IDs and count distinct valid identities.

- Q001 · How does encapsulation help acknowledgment?
- Q003 · Why an interface for detection?
- Q005 · What does an abstract exception buy?
- Q007 · Why parameterize the envelope?
- Q009 · Why a HashMap for encoders?

**Revision** — Draw the path from a service key to an incident before opening chapter 1. **Exit check** — demonstrate A,A,B → 2 for two valid UUID values and one negative case, then score at least four answers out of five.

## Day 2 · Transition matrix

Read [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java) and [UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java). Trace isTransitionAllowed, validateTransition.

**Lab** — E02 · Implement a pure allowed-edge predicate.

- Q011 · Why a HashSet of user roles?
- Q013 · Why collect futures in an ArrayList?
- Q015 · What do filter and sorted accomplish?
- Q017 · How is absence represented?
- Q019 · Are records immutable?

**Revision** — Recall Value equality without notes and identify one different invariant today. **Exit check** — demonstrate OPEN to MITIGATED → false and one negative case, then score at least four answers out of five.

## Day 3 · Rule dispatch

Read [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java) and [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java). Trace resolve.

**Lab** — E03 · Build a registry rejecting duplicate types.

- Q021 · Why enums here?
- Q023 · Which Java 21 feature is visible?
- Q025 · Why synchronize breaker methods?
- Q001 · How does encapsulation help acknowledgment?
- Q003 · Why an interface for detection?

**Revision** — Recall Transition matrix without notes and identify one different invariant today. **Exit check** — demonstrate Two ERROR_RATE implementations → reject and one negative case, then score at least four answers out of five.

## Day 4 · Deterministic time

Read [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java) and [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java). Trace utcClock.

**Lab** — E04 · Write an expiry policy accepting a Clock.

- Q027 · Where does bootstrapping begin?
- Q029 · Why supply a clock bean?
- Q031 · How are topic settings grouped?
- Q033 · Why check prod separately?
- Q035 · Where does auto-configuration end?

**Revision** — Recall Rule dispatch without notes and identify one different invariant today. **Exit check** — demonstrate now equal to deadline → expired and one negative case, then score at least four answers out of five.

## Day 5 · MVC regression

Read [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java) and [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java). Trace ingestSingle, ingestBatch.

**Lab** — E05 · Write a web slice for the two successful single statuses.

- Q037 · How does Spring choose single versus batch?
- Q039 · What centralizes error translation?
- Q041 · Where is the atomic boundary?
- Q043 · Why a separate transaction for last use?
- Q045 · How is polling stopped?

**Revision** — Recall Deterministic time without notes and identify one different invariant today. **Exit check** — demonstrate INGESTED → 201, duplicate → 200 and one negative case, then score at least four answers out of five.

## Day 6 · Tenant authorization

Read [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java) and [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java). Trace requireAccess, findProjectStatus, findMemberRole.

**Lab** — E06 · Implement deny-by-default membership lookup.

- Q073 · How does a registry differ from a strategy?
- Q075 · Why centralize creation in a factory?
- Q077 · Where is a builder useful?
- Q079 · What is the repository boundary?
- Q081 · Where is the observer style visible?

**Revision** — Recall MVC regression without notes and identify one different invariant today. **Exit check** — demonstrate User belongs to A, requests B → denied and one negative case, then score at least four answers out of five.

## Day 7 · Rotation race

Read [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java) and [RegisterUserService](../../src/main/java/com/incidentiq/auth/application/usecase/RegisterUserService.java). Trace refresh.

**Lab** — E07 · Test two exchanges for one token.

- Q053 · Where does plaintext become a verifier?
- Q055 · Why verify a dummy hash?
- Q057 · What makes a bearer token trustworthy?
- Q059 · Why lock the refresh row?
- Q061 · Why share refreshPromise?

**Revision** — Recall Tenant authorization without notes and identify one different invariant today. **Exit check** — demonstrate Two simultaneous exchanges → at most one successor issued and one negative case, then score at least four answers out of five.

## Day 8 · Cursor pagination

Read [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java) and [V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql). Trace search, findByIdAndProjectId, findBoundedLogsForSimulation.

**Lab** — E08 · Page tied timestamps in descending order.

- Q099 · What anchors account integrity?
- Q101 · Why a locking session read?
- Q103 · Why use JDBC for logging?
- Q105 · Why paginate by cursor?
- Q107 · What does SKIP LOCKED buy?

**Revision** — Recall Rotation race without notes and identify one different invariant today. **Exit check** — demonstrate T/3,T/2,T/1 at size 2 → next page T/1 and one negative case, then score at least four answers out of five.

## Day 9 · Stale edit

Read [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java) and [V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql). Trace the version predicate in the update SQL.

**Lab** — E09 · Write a conditional update test.

- Q109 · Why JSONB in the outbox?
- Q111 · Why lock group state?
- Q113 · What supports keyword retrieval?
- Q115 · How would you validate a composite index?
- Q117 · Can multiple reads disagree?

**Revision** — Recall Cursor pagination without notes and identify one different invariant today. **Exit check** — demonstrate Two edits of v4 → one v5 and one negative case, then score at least four answers out of five.

## Day 10 · Batch classification

Read [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java) and [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java). Trace insertSingle, insertBatch, deleteOlderThanBatch.

**Lab** — E10 · Classify equal IDs with content fingerprints.

- Q063 · How are machines separated from humans?
- Q065 · How do you prevent IDOR?
- Q067 · Why split the service key?
- Q069 · How does rotation avoid two successors?
- Q071 · Why validate outbound hosts?

**Revision** — Recall Stale edit without notes and identify one different invariant today. **Exit check** — demonstrate A/x,A/x,A/y → new, duplicate, conflict and one negative case, then score at least four answers out of five.

## Day 11 · Routing

Read [PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java) and [OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java). Trace forService.

**Lab** — E11 · Create service-scoped keys and test stability.

- Q125 · Why keep Kafka in a monolith?
- Q127 · What is the routing unit?
- Q129 · What does a partition represent?
- Q131 · Why acks all?
- Q133 · When is a log acknowledged?

**Revision** — Recall Batch classification without notes and identify one different invariant today. **Exit check** — demonstrate Same P and S twice → identical key and one negative case, then score at least four answers out of five.

## Day 12 · Idempotent handler

Read [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java) and [EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java). Trace recordReceiptIfAbsent, existsByConsumerAndEventId, deleteOlderThanBatch.

**Lab** — E12 · Process repeated group and event pairs.

- Q135 · What travels outside the payload?
- Q137 · Why have a projection consumer?
- Q139 · What if PostgreSQL commits while Kafka is down?
- Q141 · Why might an incident event never reach Kafka?
- Q143 · What does the claim token protect?

**Revision** — Recall Routing without notes and identify one different invariant today. **Exit check** — demonstrate G/E,G/E,H/E → two effects and one negative case, then score at least four answers out of five.

## Day 13 · Expired owner

Read [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) and [EventReplayService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java). Trace recoverExpiredClaims, publishNextBatch.

**Lab** — E13 · Simulate a crash between send and mark.

- Q145 · When should operators replay?
- Q147 · Why use a dead-letter path?
- Q149 · What converts detection into response work?
- Q151 · Why listen to several lifecycle topics?
- Q153 · Which updates matter to historical retrieval?

**Revision** — Recall Idempotent handler without notes and identify one different invariant today. **Exit check** — demonstrate T1 completes after T2 claims → zero stale updates and one negative case, then score at least four answers out of five.

## Day 14 · Publisher contract

Read [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java) and [OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java). Trace fullOutboxKafkaConsumerIdempotencyConcurrencyDltAndReplayFlow.

**Lab** — E14 · Add a broker test for incident creation.

- Q125 · Why keep Kafka in a monolith?
- Q127 · What is the routing unit?
- Q129 · What does a partition represent?
- Q131 · Why acks all?
- Q133 · When is a log acknowledged?

**Revision** — Recall Expired owner without notes and identify one different invariant today. **Exit check** — demonstrate Default incidents-created topic → current rejection, desired receipt after fix and one negative case, then score at least four answers out of five.

## Day 15 · Sliding errors

Read [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java) and [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java). Trace windowStart, isInWindow, record.

**Lab** — E15 · Count distinct errors in (end−60,end].

- Q171 · Which endpoint is excluded?
- Q173 · How are similar errors grouped?
- Q175 · Why gate on sample size?
- Q177 · How does jitter reduce retry waves?
- Q179 · Why combine ranks rather than scores?

**Revision** — Recall Publisher contract without notes and identify one different invariant today. **Exit check** — demonstrate 40,41,100 at end 100 → 2 and one negative case, then score at least four answers out of five.

## Day 16 · Fingerprint

Read [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java) and [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java). Trace generateErrorFingerprint, resolveGroupingFingerprint, normalizeMessageTemplate.

**Lab** — E16 · Group volatile messages while preserving service scope.

- Q181 · Why overlap chunks?
- Q183 · How do you avoid one long manual dominating results?
- Q185 · What must survive a cursor round trip?
- Q171 · Which endpoint is excluded?
- Q173 · How are similar errors grouped?

**Revision** — Recall Sliding errors without notes and identify one different invariant today. **Exit check** — demonstrate Order 123 and Order 456 → same template and one negative case, then score at least four answers out of five.

## Day 17 · Concurrent incident

Read [AutomaticIncidentCreationService](../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java) and [LogValidationChain](../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationChain.java). Trace process, recordDetectionRecovery, buildSanitizedLogSummary.

**Lab** — E17 · Test two event identities for one episode.

- Q083 · Which chain handles raw input?
- Q085 · What makes the dashboard facade-like?
- Q087 · Why adapt domain publication?
- Q089 · How do idempotent consumers work?
- Q091 · What loads a cache miss?

**Revision** — Recall Fingerprint without notes and identify one different invariant today. **Exit check** — demonstrate E1 and E2 for episode X → one case and one negative case, then score at least four answers out of five.

## Day 18 · Citation guard

Read [AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java) and [InvestigationSchedulingService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationSchedulingService.java). Trace validateAndMap.

**Lab** — E18 · Validate evidence and knowledge IDs against separate registries.

- Q187 · Why schedule investigation?
- Q189 · Why split a model call from the claim transaction?
- Q191 · How is an investigation grounded?
- Q193 · What is a context budget?
- Q195 · What does Spring AI contribute?

**Revision** — Recall Concurrent incident without notes and identify one different invariant today. **Exit check** — demonstrate Evidence E1 and unknown K9 → invalid and one negative case, then score at least four answers out of five.

## Day 19 · Evidence pruning

Read [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java) and [OllamaProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/ollama/OllamaProviderAdapter.java). Trace applyBudget and estimateTokens.

**Lab** — E19 · Trim context in priority order.

- Q197 · Why provide an alternative model adapter?
- Q199 · Can the model automatically fix production?
- Q201 · What prevents invented references?
- Q203 · What happens before embedding?
- Q205 · What makes a document searchable?

**Revision** — Recall Citation guard without notes and identify one different invariant today. **Exit check** — demonstrate Six timeline entries one removal over budget → keep five and one negative case, then score at least four answers out of five.

## Day 20 · Bounded overlap

Read [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java) and [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java). Trace chunk, estimateTokens.

**Lab** — E20 · Split plain text with overlap.

- Q207 · Why pgvector here?
- Q209 · How is search scoped?
- Q211 · How would you assess retrieval quality?
- Q187 · Why schedule investigation?
- Q189 · Why split a model call from the claim transaction?

**Revision** — Recall Evidence pruning without notes and identify one different invariant today. **Exit check** — demonstrate abcdef, width 4, overlap 2 → abcd,cdef and one negative case, then score at least four answers out of five.

## Day 21 · Rank fusion

Read [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java) and [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java). Trace fuse.

**Lab** — E21 · Combine two ranked lists by chunk ID.

- Q191 · How is an investigation grounded?
- Q193 · What is a context budget?
- Q195 · What does Spring AI contribute?
- Q197 · Why provide an alternative model adapter?
- Q199 · Can the model automatically fix production?

**Revision** — Recall Bounded overlap without notes and identify one different invariant today. **Exit check** — demonstrate A,B and B,C with k=10 → B first and one negative case, then score at least four answers out of five.

## Day 22 · Cosine similarity

Read [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java) and [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java). Trace semanticSearch and keywordSearch.

**Lab** — E22 · Implement cosine and compare with SQL distance.

- Q155 · Why version cache keys?
- Q157 · What if a cache read fails?
- Q159 · Why evict after commit?
- Q161 · How do replicas share a budget?
- Q163 · Why distinguish 429 from 503?

**Revision** — Recall Rank fusion without notes and identify one different invariant today. **Exit check** — demonstrate [1,0] and [0,1] → 0 and one negative case, then score at least four answers out of five.

## Day 23 · Shared quota

Read [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java) and [RedisDistributedLockAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/lock/RedisDistributedLockAdapter.java). Trace consume, isDistributedBackendHealthy.

**Lab** — E23 · Implement refill and debit as one critical section.

- Q165 · Why compare ownership before unlock?
- Q167 · Can cached metadata grant membership?
- Q169 · Is the subscriber registry Redis Pub/Sub?
- Q155 · Why version cache keys?
- Q157 · What if a cache read fails?

**Revision** — Recall Cosine similarity without notes and identify one different invariant today. **Exit check** — demonstrate 1 token, 2/s, 1s later, cost 2 → 1 left with cap 5 and one negative case, then score at least four answers out of five.

## Day 24 · Cache canonicalization

Read [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java) and [PostCommitCacheInvalidation](../../src/main/java/com/incidentiq/reliability/application/support/PostCommitCacheInvalidation.java). Trace projectMetadata, serviceMetadata, dashboardOverview.

**Lab** — E24 · Build stable scoped filter keys.

- Q159 · Why evict after commit?
- Q161 · How do replicas share a budget?
- Q163 · Why distinguish 429 from 503?
- Q165 · Why compare ownership before unlock?
- Q167 · Can cached metadata grant membership?

**Revision** — Recall Shared quota without notes and identify one different invariant today. **Exit check** — demonstrate a=1,b=2 and b=2,a=1 → same hash and one negative case, then score at least four answers out of five.

## Day 25 · Retry timing

Read [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java) and [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). Trace exponentialWithJitter.

**Lab** — E25 · Implement bounded jitter.

- Q213 · How does a dependency recover?
- Q215 · What protects a slow LLM caller?
- Q217 · Why shed traffic before total failure?
- Q219 · How does delivery survive a worker crash?
- Q221 · Why carry correlation IDs?

**Revision** — Recall Cache canonicalization without notes and identify one different invariant today. **Exit check** — demonstrate Attempt 3, 100 ms, random 0.5, max 1s → 400 ms and one negative case, then score at least four answers out of five.

## Day 26 · Bounded executor

Read [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java) and [HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java). Trace pollAndPublish, start, stop.

**Lab** — E26 · Prove overload slows submission.

- Q223 · Why measure at the HTTP boundary?
- Q225 · What does an error budget express?
- Q227 · How do you separate lag from backlog?
- Q229 · How do you triage a latency alert?
- Q231 · How do you handle traffic spikes?

**Revision** — Recall Retry timing without notes and identify one different invariant today. **Exit check** — demonstrate One busy thread and one queued task → third runs in caller and one negative case, then score at least four answers out of five.

## Day 27 · Budget drill

Read [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java) and [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). Trace recordOutcome, snapshot.

**Lab** — E27 · Compute a hypothetical monthly request budget.

- Q213 · How does a dependency recover?
- Q215 · What protects a slow LLM caller?
- Q217 · Why shed traffic before total failure?
- Q219 · How does delivery survive a worker crash?
- Q221 · Why carry correlation IDs?

**Revision** — Recall Bounded executor without notes and identify one different invariant today. **Exit check** — demonstrate 10000 requests at 99.9 percent and 12 errors → 2 over and one negative case, then score at least four answers out of five.

## Day 28 · Deployment check

Read [smoke-test.sh](../../scripts/deployment/smoke-test.sh) and [Dockerfile](../../Dockerfile). Trace the readiness and authorization checks in the shell script.

**Lab** — E28 · Extend a synthetic probe with failure assertions.

- Q233 · Why use two Java stages?
- Q235 · What runs the SPA in production?
- Q237 · Where is the network edge?
- Q239 · Why disable proxy buffering?
- Q241 · What separates compile from verification?

**Revision** — Recall Budget drill without notes and identify one different invariant today. **Exit check** — demonstrate SPA 200 but readiness 503 → fail and one negative case, then score at least four answers out of five.

## Day 29 · Architecture regression

Read [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java) and [IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java). Trace domainMustNotDependOnInfrastructure and noClasses().

**Lab** — E29 · Add a rule that keeps detection domain independent of web code.

- Q249 · Why test transitions without Spring?
- Q251 · What does a web slice isolate?
- Q253 · What can ArchUnit enforce?
- Q255 · Why use Testcontainers for replay?
- Q257 · Why separate Vitest from Playwright?

**Revision** — Recall Deployment check without notes and identify one different invariant today. **Exit check** — demonstrate Domain depends on web controller → failing rule and one negative case, then score at least four answers out of five.

## Day 30 · System defense

Read [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java) and [release.yml](../../../.github/workflows/release.yml). Trace main.

**Lab** — E30 · Design a replay-safe vertical integration test.

- Q243 · Does the release job actually deploy?
- Q245 · What is stronger than a dump checksum?
- Q247 · What does rollback replace?
- Q233 · Why use two Java stages?
- Q235 · What runs the SPA in production?

**Revision** — Recall Architecture regression without notes and identify one different invariant today. **Exit check** — demonstrate Submit duplicate evidence under a threshold fixture → one case and one negative case, then score at least four answers out of five.
