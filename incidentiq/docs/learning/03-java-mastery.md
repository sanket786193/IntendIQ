# 03 java mastery

[Contents](README.md) · [04 spring boot mastery](04-spring-boot-mastery.md) →

Read each section as a language choice, then attempt the last question. Compare alternative answers in chapter 23. Classes combine data and behavior, interfaces name contracts, and composition supplies collaborators. In this project a real Java 21 example is the virtual thread factory. Records and streams predate Java 21.

### How does encapsulation help acknowledgment?

[Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java) · The Incident class owns the acknowledgment rules and each object holds its own status. acknowledge guards repeated actions and records actor-related state.

**Try it** — What if two copies acknowledge? Write a counterexample before reading the answer key.

### Why an interface for detection?

[DetectionStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/DetectionStrategy.java) · An interface states a contract for interchangeable evaluators. Composition lets the engine delegate to a rule-specific implementation.

**Try it** — How would you add a rule? Write a counterexample before reading the answer key.

### What does an abstract exception buy?

[IncidentIqException](../../src/main/java/com/incidentiq/common/exception/IncidentIqException.java) · A shared superclass lets related failures share handling. IncidentException inherits the base while keeping failures classifiable.

**Try it** — Could you instantiate the base? Write a counterexample before reading the answer key.

### Why parameterize the envelope?

[EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java) · A generic type binds payload shape to metadata in Java. LogIngestedPayload can be used without casting an Object.

**Try it** — Can generics validate wire JSON? Write a counterexample before reading the answer key.

### Why a HashMap for encoders?

[SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) · It maps an identifier to a password implementation. Expected constant lookup suits named choices and avoids scanning a list.

**Try it** — Would you mutate this map across requests? Write a counterexample before reading the answer key.

### Why a HashSet of user roles?

[UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java) · A set models distinct associations under equality. Hashing gives expected constant membership in memory.

**Try it** — Does that prevent concurrent duplicate inserts? Write a counterexample before reading the answer key.

### Why collect futures in an ArrayList?

[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) · It provides compact indexed references with amortized constant append. The claimed count allows preallocation before joining the batch.

**Try it** — What if one send stalls? Write a counterexample before reading the answer key.

### What do filter and sorted accomplish?

[DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java) · Stream stages select applicable rules and impose lock order. Lambdas express predicates and comparing uses the rule identity.

**Try it** — Would parallelStream improve this? Write a counterexample before reading the answer key.

### How is absence represented?

[ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java) · Repository Optional distinguishes missing data from a value. The permission path must stop if membership is missing.

**Try it** — Would returning null be equivalent? Write a counterexample before reading the answer key.

### Are records immutable?

[TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java) · Record components are final references. BudgetedSections packages multiple related results without setters.

**Try it** — What about a mutable list component? Write a counterexample before reading the answer key.

### Why enums here?

[IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java) · Named states bound the transition vocabulary. EnumSet makes membership cheap and Map.copyOf freezes the outer mapping.

**Try it** — Can a new status silently gain permissions? Write a counterexample before reading the answer key.

### Which Java 21 feature is visible?

[OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java) · Thread.ofVirtual builds virtual worker threads. A ThreadPoolExecutor still constrains work and CallerRunsPolicy shifts overload to the submitter.

**Try it** — Does this remove the need for backpressure? Write a counterexample before reading the answer key.

### Why synchronize breaker methods?

[CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java) · A monitor serializes related state updates and provides visibility. Multiple fields participate in allowCall and failure accounting.

**Try it** — Could one AtomicInteger replace it? Write a counterexample before reading the answer key.



[OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java)

```java
private final ThreadPoolExecutor executor;
private final AtomicBoolean running = new AtomicBoolean(false);
private final AtomicBoolean pollActive = new AtomicBoolean(false);
this.executor = new ThreadPoolExecutor(
Thread.ofVirtual().name("outbox-pub-", 0).factory(),
new ThreadPoolExecutor.CallerRunsPolicy()
if (!running.get() || !pollActive.compareAndSet(false, true)) {
executor.shutdown();
log.warn("Outbox publisher graceful shutdown deadline elapsed; forcing remaining tasks to stop");
executor.shutdownNow();
executor.shutdownNow();
```



[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java)

```java
public int publishNextBatch(Executor executor) {
List<CompletableFuture<Void>> futures = new ArrayList<>(claimed.size());
futures.add(CompletableFuture.runAsync(() -> publishSingleEvent(event, claimToken), executor));
CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
```

An ExecutorService accepts tasks and exposes shutdown. A CompletableFuture represents eventual completion. Here runAsync receives an executor, then allOf joins the batch. Thread safety requires both visibility and correct multi-step updates. Compare the single compare-and-set poll gate to the synchronized breaker state. Exercise — implement a one-at-a-time poller that resets its flag in finally. Prove a thrown exception does not permanently block polling.
