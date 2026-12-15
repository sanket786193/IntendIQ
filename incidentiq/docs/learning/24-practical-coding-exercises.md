# 24 practical coding exercises

[Contents](README.md) · [25 project explanation scripts](25-project-explanation-scripts.md) →

Work in a scratch test or learning branch. These are assignments, not production patches. Inputs are synthetic. See the separate [solution manual](solutions.md) only after writing tests.

### E01 · Value equality · Beginner

Parse two textual UUIDs into typed IDs and count distinct valid identities. Reject missing input.

**Example** — A,A,B → 2 for two valid UUID values.

**Hint** — Use record equality. Compare [UserId](../../src/main/java/com/incidentiq/user/domain/model/UserId.java).

### E02 · Transition matrix · Beginner

Implement a pure allowed-edge predicate. Reject null and terminal edges.

**Example** — OPEN to MITIGATED → false.

**Hint** — Draw chapter 13 first. Compare [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java).

### E03 · Rule dispatch · Beginner

Build a registry rejecting duplicate types. Avoid a calculation switch.

**Example** — Two ERROR_RATE implementations → reject.

**Hint** — Key by enum. Compare [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java).

### E04 · Deterministic time · Beginner

Write an expiry policy accepting a Clock. No sleeps.

**Example** — now equal to deadline → expired.

**Hint** — Use an inclusive boundary. Compare [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java).

### E05 · MVC regression · Beginner

Write a web slice for the two successful single statuses. Supply a service principal and stub only the port.

**Example** — INGESTED → 201, duplicate → 200.

**Hint** — Capture the command. Compare [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java).

### E06 · Tenant authorization · Intermediate

Implement deny-by-default membership lookup. Never accept the actor from an untrusted body.

**Example** — User belongs to A, requests B → denied.

**Hint** — Use a composite key. Compare [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java).

### E07 · Rotation race · Advanced

Test two exchanges for one token. Independent transactions, no raw tokens logged.

**Example** — Two simultaneous exchanges → at most one successor issued.

**Hint** — Barrier before the request. Compare [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java).

### E08 · Cursor pagination · Intermediate

Page tied timestamps in descending order. Scope every page.

**Example** — T/3,T/2,T/1 at size 2 → next page T/1.

**Hint** — Use a strict tuple comparison. Compare [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java).

### E09 · Stale edit · Intermediate

Write a conditional update test. Do not overwrite the winner.

**Example** — Two edits of v4 → one v5.

**Hint** — Examine row count. Compare [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java).

### E10 · Batch classification · Intermediate

Classify equal IDs with content fingerprints. Retain input order.

**Example** — A/x,A/x,A/y → new, duplicate, conflict.

**Hint** — Map ID to original digest. Compare [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java).

### E11 · Routing · Intermediate

Create service-scoped keys and test stability. Different projects must differ.

**Example** — Same P and S twice → identical key.

**Hint** — Use fixed-width UUID components. Compare [PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java).

### E12 · Idempotent handler · Intermediate

Process repeated group and event pairs. Receipt and effect must roll back together.

**Example** — G/E,G/E,H/E → two effects.

**Hint** — Use a unique key. Compare [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java).

### E13 · Expired owner · Advanced

Simulate a crash between send and mark. No broker sleeps.

**Example** — T1 completes after T2 claims → zero stale updates.

**Hint** — Advance a fake clock. Compare [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java).

### E14 · Publisher contract · Advanced

Add a broker test for incident creation. Real producer adapter, bounded wait.

**Example** — Default incidents-created topic → current rejection, desired receipt after fix.

**Hint** — Inspect the second allowlist. Compare [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java).

### E15 · Sliding errors · Intermediate

Count distinct errors in (end−60,end]. Support out-of-order arrivals.

**Example** — 40,41,100 at end 100 → 2.

**Hint** — Tree buckets plus a set. Compare [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java).

### E16 · Fingerprint · Intermediate

Group volatile messages while preserving service scope. Use a version and fixed exception context.

**Example** — Order 123 and Order 456 → same template.

**Hint** — Normalize numeric spans. Compare [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java).

### E17 · Concurrent incident · Advanced

Test two event identities for one episode. PostgreSQL, two sessions and a timeout.

**Example** — E1 and E2 for episode X → one case.

**Hint** — Look beyond receipts. Compare [AutomaticIncidentCreationService](../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java).

### E18 · Citation guard · Intermediate

Validate evidence and knowledge IDs against separate registries. No silent invented references.

**Example** — Evidence E1 and unknown K9 → invalid.

**Hint** — Keep the namespaces separate. Compare [AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java).

### E19 · Evidence pruning · Intermediate

Trim context in priority order. Respect section floors.

**Example** — Six timeline entries one removal over budget → keep five.

**Hint** — Track total cost incrementally. Compare [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java).

### E20 · Bounded overlap · Intermediate

Split plain text with overlap. Positive stride, no redundant suffix.

**Example** — abcdef, width 4, overlap 2 → abcd,cdef.

**Hint** — Stop at the last character. Compare [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java).

### E21 · Rank fusion · Intermediate

Combine two ranked lists by chunk ID. Stable ties.

**Example** — A,B and B,C with k=10 → B first.

**Hint** — Store best rank too. Compare [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java).

### E22 · Cosine similarity · Intermediate

Implement cosine and compare with SQL distance. Reject mismatches and zero norms.

**Example** — [1,0] and [0,1] → 0.

**Hint** — Accumulate three sums. Compare [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java).

### E23 · Shared quota · Intermediate

Implement refill and debit as one critical section. No negative elapsed refill.

**Example** — 1 token, 2/s, 1s later, cost 2 → 1 left with cap 5.

**Hint** — Inject time. Compare [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java).

### E24 · Cache canonicalization · Intermediate

Build stable scoped filter keys. Distinct project and actor views must differ.

**Example** — a=1,b=2 and b=2,a=1 → same hash.

**Hint** — Sort and encode with lengths. Compare [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java).

### E25 · Retry timing · Intermediate

Implement bounded jitter. Prevent numeric overflow.

**Example** — Attempt 3, 100 ms, random 0.5, max 1s → 400 ms.

**Hint** — Clamp before shifting. Compare [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java).

### E26 · Bounded executor · Advanced

Prove overload slows submission. No sleeps, release latches in finally.

**Example** — One busy thread and one queued task → third runs in caller.

**Hint** — CallerRunsPolicy. Compare [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java).

### E27 · Budget drill · Intermediate

Compute a hypothetical monthly request budget. Use exact decimal arithmetic.

**Example** — 10000 requests at 99.9 percent and 12 errors → 2 over.

**Hint** — Represent target in thousandths. Compare [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java).

### E28 · Deployment check · Intermediate

Extend a synthetic probe with failure assertions. Local fixtures, bounded requests, no credentials printed.

**Example** — SPA 200 but readiness 503 → fail.

**Hint** — Stub each response. Compare [smoke-test.sh](../../scripts/deployment/smoke-test.sh).

### E29 · Architecture regression · Intermediate

Add a rule that keeps detection domain independent of web code. Use a separate fixture.

**Example** — Domain depends on web controller → failing rule.

**Hint** — Inspect package patterns. Compare [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java).

### E30 · System defense · Advanced

Design a replay-safe vertical integration test. Isolated stores, bounded waits and synthetic keys.

**Example** — Submit duplicate evidence under a threshold fixture → one case.

**Hint** — Observe each durable boundary. Compare [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java).
