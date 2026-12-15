# Solution manual

[Problems](24-practical-coding-exercises.md) · Worked algorithms and test arrangements. The snippets are educational and have not been compiled.

## E01 · Value equality

Parse once per string and add UserId values to a HashSet. Reject null before parsing.

**Cost** — Expected O(n) time and O(k) space for k distinct IDs. Check [UserId](../../src/main/java/com/incidentiq/user/domain/model/UserId.java).

## E02 · Transition matrix

Populate an EnumMap with EnumSets from chapter 13. Return false for missing keys. Iterate every pair against the policy test.

**Cost** — O(1) lookup and fixed space for this enum. Check [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java).

## E03 · Rule dispatch

Insert with putIfAbsent. On collision fail initialization. Resolve absent types explicitly and delegate evaluation to the selected value.

**Cost** — O(n) construction, O(n) space and O(1) enum lookup. Check [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java).

## E04 · Deterministic time

Inject Clock.fixed into the test. Compute !clock.instant().isBefore(deadline) and test one nanosecond either side.

**Cost** — O(1) time and space. Check [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java).

## E05 · MVC regression

Arrange a verified principal, stub each port outcome, POST a valid fixture and check status and captured project ID. Assert a missing credential never reaches the port.

**Cost** — Two requests, O(b) fixture bytes. Check [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java).

## E06 · Tenant authorization

Look up authenticated actor and requested project together. Require role permission before returning context. Test a valid ID in another project.

**Cost** — Expected O(1) in a map, O(n) storage or indexed DB lookup. Check [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java).

## E07 · Rotation race

Start separate transactions at a barrier. Lock the same row, mark used and save successor once. Check the losing path revokes the family after commit including the successor.

**Cost** — Two write paths, constant fixture size plus lock wait. Check [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java).

## E08 · Cursor pagination

Order by occurred_at DESC and id DESC. Restrict next page to tuples below the last pair and project equality. Test malformed cursor and a cross-project row.

**Cost** — Matching index O(log n + p), O(p) result. Check [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java).

## E09 · Stale edit

Read version 4 twice. Execute updates with WHERE id, project_id and version predicates and increment once. Assert one affected row then zero and reload state.

**Cost** — Two indexed probes, constant client space. Check [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java).

## E10 · Batch classification

Store the first fingerprint with putIfAbsent. Equal previous digest means duplicate, different means conflict. Recheck against durable uniqueness under concurrency.

**Cost** — Expected O(n+b) time, O(k) map. Check [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java).

## E11 · Routing

Join canonical project and service UUID strings with a colon. Check equality before testing routing. Different keys can still hash to one partition.

**Cost** — O(1) for fixed UUID sizes. Check [PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java).

## E12 · Idempotent handler

Insert receipt on conflict do nothing. Apply effect only on one inserted row. Throw after the effect and ensure both rows disappear before retry.

**Cost** — Typically O(log n) unique probe, O(n) stored receipts. Check [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java).

## E13 · Expired owner

Claim under T1, simulate send, advance past lease and recover. Claim T2. Check the old token predicate fails and the newest mark succeeds. Verify downstream receipt count.

**Cost** — Constant operations per event plus indexed claim cost. Check [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java).

## E14 · Publisher contract

Use a test broker and committed outbox fixture. Assert current FAILED status then define the desired contract separately. After remediation require one matching record and reject unknown destinations.

**Cost** — O(b) serialization with bounded polling. Check [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java).

## E15 · Sliding errors

Deduplicate by ID, group by event time, remove buckets at or below the start and sum up to the end. Reject arrivals older than supported history.

**Cost** — O(log n) insert, O(n) worst scan and storage. Check [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java).

## E16 · Fingerprint

Replace digit runs with a marker in this exercise. Join version, project, service, environment, exception, logger, frame and template. Hash UTF-8 with SHA-256. Test a changed frame.

**Cost** — O(b) for a digit scan and byte buffer. Check [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java).

## E17 · Concurrent incident

Create one candidate and launch callers behind a barrier. Count rows by primary episode after both finish. Assert no duplicate creation timeline and classify a possible constraint loser.

**Cost** — Constant calls, indexed probes and contention. Check [AutomaticIncidentCreationService](../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java).

## E18 · Citation guard

Build two typed sets. Visit every reference using the appropriate set. Reject unknown IDs and test that a knowledge ID cannot stand in for a log.

**Cost** — Expected O(n+m) time and O(n) registry. Check [AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java).

## E19 · Evidence pruning

Compute costs once. Remove tails from timeline, notes, groups then evidence down to 5,3,3,5. Return an explicit overflow flag if floors still exceed budget.

**Cost** — O(n+b) time and O(n) cost array. Check [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java).

## E20 · Bounded overlap

Validate 0 ≤ overlap < width. Emit from start to min(length,start+width). Break at length, otherwise advance by width minus overlap. Add heading metadata separately.

**Cost** — O(emitted characters) time and output. Check [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java).

## E21 · Rank fusion

Add 1.0/(k+rank) at each one-based position. Sort by descending sum, best rank then ID. Keep provenance for audit.

**Cost** — O(n+u log u) time and O(u) space. Check [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java).

## E22 · Cosine similarity

In one loop compute dot product and squared norms, then divide by their norm product. Check against one minus pgvector cosine distance on the same fixture.

**Cost** — O(d) time and O(1) auxiliary space. Check [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java).

## E23 · Shared quota

Compute min(capacity,old+max(0,elapsed)*rate). Deduct only when enough. Update timestamp without regression and expire idle keys. Race simultaneous callers.

**Cost** — O(1) per operation and O(k) buckets. Check [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java).

## E24 · Cache canonicalization

Sort entries, encode lengths and values unambiguously, hash the canonical bytes and prepend version and scope. Test separator characters and missing values.

**Cost** — O(n log n + b) time and O(b) space. Check [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java).

## E25 · Retry timing

Clamp exponent to 0..20, cap exponential delay, multiply by 0.85 + 0.30 times clamped random and round and clamp again to 1..max.

**Cost** — O(1) time and space. Check [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java).

## E26 · Bounded executor

Create one worker with a one-slot queue. Block the first task on a latch and queue a second. Capture the third thread identity and compare with submitter. Release and await termination.

**Cost** — O(workers + queue) space and task-dependent time. Check [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java).

## E27 · Budget drill

Compute allowed failures by integer multiplication and division with overflow protection. Subtract observed failures and handle zero traffic separately.

**Cost** — O(1) fixed-width arithmetic and storage. Check [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java).

## E28 · Deployment check

Serve controlled statuses locally. Require page identity, readiness JSON UP, expected anonymous rejection and a blocked metrics path. Fail on timeouts and unexpected redirects.

**Cost** — Fixed request count and O(b) response bytes. Check [smoke-test.sh](../../scripts/deployment/smoke-test.sh).

## E29 · Architecture regression

Import fixture classes with ClassFileImporter. Select detection domain packages using noClasses and prohibit dependencies on infrastructure.web packages. Verify a clean control and offending fixture.

**Cost** — O(V+E) dependency graph traversal and graph storage. Check [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java).

## E30 · System defense

Seed a project, service and rule, send distinct threshold-crossing errors then replay one. Query log, outbox, receipt, candidate, incident and timeline counts. Report F1 separately before testing AI fan-out.

**Cost** — O(n) input and fixture storage plus broker and database waits. Check [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java).
## Java reference fragments
```java
static double cosine(double[] a, double[] b) {
    if (a.length != b.length) throw new IllegalArgumentException();
    double dot = 0, aa = 0, bb = 0;
    for (int i = 0; i < a.length; i++) {
        dot += a[i] * b[i];
        aa += a[i] * a[i];
        bb += b[i] * b[i];
    }
    if (aa == 0 || bb == 0) throw new IllegalArgumentException();
    return dot / (Math.sqrt(aa) * Math.sqrt(bb));
}

static List<String> split(String text, int width, int overlap) {
    if (overlap < 0 || width <= overlap) throw new IllegalArgumentException();
    var out = new ArrayList<String>();
    for (int i = 0; i < text.length(); i += width - overlap) {
        int end = i + Math.min(width, text.length() - i);
        out.add(text.substring(i, end));
        if (end == text.length()) break;
    }
    return List.copyOf(out);
}
```
These examples assume ordinary finite embedding values and UTF-16 character boundaries. Test extreme magnitudes and surrogate pairs before adapting them to real data.
