# 18 reliability mastery

[Contents](README.md) · [19 observability mastery](19-observability-mastery.md) →

A service level indicator (SLI) is what you count, for example successful eligible requests divided by all eligible requests. A service level objective (SLO) sets a target over a window. Availability alone misses delayed incident creation. Propose a separate freshness target after measuring. Recovery point objective limits acceptable lost history and recovery time objective limits outage duration. Neither is established by the existence of backup scripts.

|Failure|Expected boundary|What to inspect or test|
|---|---|---|
|PostgreSQL unavailable|Readiness includes db in base settings. Durable writes cannot finish|Check pool timeouts and rollback. Restore isolated backup, then reconcile offsets, receipts, jobs and outbox before reopening writes|
|Kafka unavailable|Database acceptance can precede delivery|Check due rows, failed attempts, pressure and disk. Verify controlled backlog drain|
|Redis unavailable|Loader fallback or category-specific admission|Check fallback series, 503s and DB saturation|
|OpenAI or Ollama stalls|Per-provider guard and job attempt handling|Review timeout, circuit state and next attempt. Deterministic fixtures only establish contract behavior|
|Embedding outage|Indexing jobs and retrieval depend on selected strategy|Test keyword-only search separately and inspect active revision visibility|
|Channel timeout|Remote acceptance may be ambiguous|Reconcile destination and attempt ledger before retry|
|Worker crash or restart|Expired durable work can be reclaimed|Compare ownership and stale completion counts. Refresh SSE clients from persisted state|
|Traffic spike|API filter, quota and bounded workers may reject|Compare 429 and 503, queue age, Hikari and CPU. Check recovery after pressure falls|

### How does a dependency recover?

[CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java) · A breaker permits limited probes after an open interval. Successful probes can restore normal calls.

**Try it** — What if every instance probes together? Write a counterexample before reading the answer key.

### What protects a slow LLM caller?

[ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java) · A semaphore and fixed executor bound concurrent provider work. A time limit constrains how long a caller waits.

**Try it** — Where can starvation still appear? Write a counterexample before reading the answer key.

### Why shed traffic before total failure?

[BackpressureCoordinatorAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/backpressure/BackpressureCoordinatorAdapter.java) · Pressure signals can trigger earlier admission limits. Rejecting optional work preserves scarce resources.

**Try it** — How would you choose thresholds? Write a counterexample before reading the answer key.

### How does delivery survive a worker crash?

[NotificationDeliveryExecutionService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java) · Claims expire and recovery can release stuck work. Attempts separate a destination from each execution.

**Try it** — What if the remote side already sent mail? Write a counterexample before reading the answer key.

### Why carry correlation IDs?

[CorrelationIdFilter](../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java) · They connect application logs for one request. A propagated identifier helps locate related asynchronous evidence.

**Try it** — Is that the same as a span ID? Write a counterexample before reading the answer key.

### Why measure at the HTTP boundary?

[HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java) · The filter observes request outcomes across handlers. It feeds indicators used in service-level reporting.

**Try it** — Can a successful ingestion response hide a failure? Write a counterexample before reading the answer key.

### What does an error budget express?

[SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java) · Allowed failure relative to a target and observation count. Budget snapshots depend on the counted population.

**Try it** — For 10000 eligible requests at a hypothetical 99.9 percent target? Write a counterexample before reading the answer key.

### How do you separate lag from backlog?

[MicrometerMessagingMetricsAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/MicrometerMessagingMetricsAdapter.java) · Outbox pending work precedes the broker while lag follows publication. Compare pending rows, send failures and consumer offsets.

**Try it** — What if lag is zero with no new incidents? Write a counterexample before reading the answer key.

### How do you triage a latency alert?

[incidentiq-alerts.yml](../../infra/prometheus/rules/incidentiq-alerts.yml) · Check rate, errors and histogram quantiles by bounded route. Then compare Hikari saturation and provider timings.

**Try it** — Why avoid averaging instance p99 values? Write a counterexample before reading the answer key.

### How do you handle traffic spikes?

[OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java) · A bounded queue and caller participation slow submission. The next polling cycle depends on completion and available work.

**Try it** — What if backlog keeps rising? Write a counterexample before reading the answer key.

Graceful shutdown is configured in application.yml with a base 25s phase timeout. Compare actual send deadlines, database timeouts and container stop grace. Forced termination still needs idempotent recovery. These are failure hypotheses and test targets, not live injection results.
