# 23 interview question bank

[Contents](README.md) · [24 practical coding exercises](24-practical-coding-exercises.md) →

Cover the answer, respond in one or two sentences, then defend the mechanism. Each consecutive pair probes a decision and a harder case.

## Java

### Q001 · Beginner · How does encapsulation help acknowledgment?

<details><summary>Answer and follow-up</summary>

**Short answer** — The Incident class owns the acknowledgment rules and each object holds its own status.

**Reasoning** — acknowledge guards repeated actions and records actor-related state. An in-memory guard cannot serialize copies. Check the database version.

**Read** [Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java). **Follow-up** — What if two copies acknowledge?

**Avoid** public status setters.

</details>

### Q002 · Advanced · What if two copies acknowledge?

<details><summary>Answer and follow-up</summary>

**Short answer** — An in-memory guard cannot serialize copies. Check the database version.

**Reasoning** — The Incident class owns the acknowledgment rules and each object holds its own status. acknowledge guards repeated actions and records actor-related state.

**Read** [Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java). **Follow-up** — How would you demonstrate this in Incident with a negative control?

**Avoid** public status setters.

</details>

### Q003 · Intermediate · Why an interface for detection?

<details><summary>Answer and follow-up</summary>

**Short answer** — An interface states a contract for interchangeable evaluators.

**Reasoning** — Composition lets the engine delegate to a rule-specific implementation. Implement the contract and register its type, then exercise unsupported configurations.

**Read** [DetectionStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/DetectionStrategy.java). **Follow-up** — How would you add a rule?

**Avoid** subclassing the entire engine.

</details>

### Q004 · Advanced · How would you add a rule?

<details><summary>Answer and follow-up</summary>

**Short answer** — Implement the contract and register its type, then exercise unsupported configurations.

**Reasoning** — An interface states a contract for interchangeable evaluators. Composition lets the engine delegate to a rule-specific implementation.

**Read** [DetectionStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/DetectionStrategy.java). **Follow-up** — How would you demonstrate this in DetectionStrategy with a negative control?

**Avoid** subclassing the entire engine.

</details>

### Q005 · Beginner · What does an abstract exception buy?

<details><summary>Answer and follow-up</summary>

**Short answer** — A shared superclass lets related failures share handling.

**Reasoning** — IncidentException inherits the base while keeping failures classifiable. Abstract classes require concrete subtypes. A single error enum would trade catch specificity for fewer types.

**Read** [IncidentIqException](../../src/main/java/com/incidentiq/common/exception/IncidentIqException.java). **Follow-up** — Could you instantiate the base?

**Avoid** catching every runtime error as bad input.

</details>

### Q006 · Advanced · Could you instantiate the base?

<details><summary>Answer and follow-up</summary>

**Short answer** — Abstract classes require concrete subtypes. A single error enum would trade catch specificity for fewer types.

**Reasoning** — A shared superclass lets related failures share handling. IncidentException inherits the base while keeping failures classifiable.

**Read** [IncidentIqException](../../src/main/java/com/incidentiq/common/exception/IncidentIqException.java). **Follow-up** — How would you demonstrate this in IncidentIqException with a negative control?

**Avoid** catching every runtime error as bad input.

</details>

### Q007 · Intermediate · Why parameterize the envelope?

<details><summary>Answer and follow-up</summary>

**Short answer** — A generic type binds payload shape to metadata in Java.

**Reasoning** — LogIngestedPayload can be used without casting an Object. Erasure leaves runtime decoding to the codec and schema checks.

**Read** [EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java). **Follow-up** — Can generics validate wire JSON?

**Avoid** trusting a type parameter at the broker.

</details>

### Q008 · Advanced · Can generics validate wire JSON?

<details><summary>Answer and follow-up</summary>

**Short answer** — Erasure leaves runtime decoding to the codec and schema checks.

**Reasoning** — A generic type binds payload shape to metadata in Java. LogIngestedPayload can be used without casting an Object.

**Read** [EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java). **Follow-up** — How would you demonstrate this in EventEnvelope with a negative control?

**Avoid** trusting a type parameter at the broker.

</details>

### Q009 · Beginner · Why a HashMap for encoders?

<details><summary>Answer and follow-up</summary>

**Short answer** — It maps an identifier to a password implementation.

**Reasoning** — Expected constant lookup suits named choices and avoids scanning a list. Build it during initialization. Ordinary HashMap has no concurrent-write guarantee.

**Read** [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java). **Follow-up** — Would you mutate this map across requests?

**Avoid** assuming sorted iteration.

</details>

### Q010 · Advanced · Would you mutate this map across requests?

<details><summary>Answer and follow-up</summary>

**Short answer** — Build it during initialization. Ordinary HashMap has no concurrent-write guarantee.

**Reasoning** — It maps an identifier to a password implementation. Expected constant lookup suits named choices and avoids scanning a list.

**Read** [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java). **Follow-up** — How would you demonstrate this in SecurityConfig with a negative control?

**Avoid** assuming sorted iteration.

</details>

### Q011 · Intermediate · Why a HashSet of user roles?

<details><summary>Answer and follow-up</summary>

**Short answer** — A set models distinct associations under equality.

**Reasoning** — Hashing gives expected constant membership in memory. Only a database key protects separate transactions. Mutable equality fields also threaten membership.

**Read** [UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java). **Follow-up** — Does that prevent concurrent duplicate inserts?

**Avoid** equating Java equality with SQL uniqueness.

</details>

### Q012 · Advanced · Does that prevent concurrent duplicate inserts?

<details><summary>Answer and follow-up</summary>

**Short answer** — Only a database key protects separate transactions. Mutable equality fields also threaten membership.

**Reasoning** — A set models distinct associations under equality. Hashing gives expected constant membership in memory.

**Read** [UserEntity](../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java). **Follow-up** — How would you demonstrate this in UserEntity with a negative control?

**Avoid** equating Java equality with SQL uniqueness.

</details>

### Q013 · Beginner · Why collect futures in an ArrayList?

<details><summary>Answer and follow-up</summary>

**Short answer** — It provides compact indexed references with amortized constant append.

**Reasoning** — The claimed count allows preallocation before joining the batch. The allOf join waits for the slow branch. Bound sends and account for lease time.

**Read** [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java). **Follow-up** — What if one send stalls?

**Avoid** calling parallel work wait-free.

</details>

### Q014 · Advanced · What if one send stalls?

<details><summary>Answer and follow-up</summary>

**Short answer** — The allOf join waits for the slow branch. Bound sends and account for lease time.

**Reasoning** — It provides compact indexed references with amortized constant append. The claimed count allows preallocation before joining the batch.

**Read** [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java). **Follow-up** — How would you demonstrate this in OutboxPublishCoordinator with a negative control?

**Avoid** calling parallel work wait-free.

</details>

### Q015 · Intermediate · What do filter and sorted accomplish?

<details><summary>Answer and follow-up</summary>

**Short answer** — Stream stages select applicable rules and impose lock order.

**Reasoning** — Lambdas express predicates and comparing uses the rule identity. Extra threads complicate transaction context and ordered locking. Keep database effects sequential unless redesigned.

**Read** [DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java). **Follow-up** — Would parallelStream improve this?

**Avoid** assuming streams imply concurrency.

</details>

### Q016 · Advanced · Would parallelStream improve this?

<details><summary>Answer and follow-up</summary>

**Short answer** — Extra threads complicate transaction context and ordered locking. Keep database effects sequential unless redesigned.

**Reasoning** — Stream stages select applicable rules and impose lock order. Lambdas express predicates and comparing uses the rule identity.

**Read** [DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java). **Follow-up** — How would you demonstrate this in DetectionEngineService with a negative control?

**Avoid** assuming streams imply concurrency.

</details>

### Q017 · Beginner · How is absence represented?

<details><summary>Answer and follow-up</summary>

**Short answer** — Repository Optional distinguishes missing data from a value.

**Reasoning** — The permission path must stop if membership is missing. Null moves the obligation to every caller. Optional still needs explicit handling.

**Read** [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java). **Follow-up** — Would returning null be equivalent?

**Avoid** blind get calls.

</details>

### Q018 · Advanced · Would returning null be equivalent?

<details><summary>Answer and follow-up</summary>

**Short answer** — Null moves the obligation to every caller. Optional still needs explicit handling.

**Reasoning** — Repository Optional distinguishes missing data from a value. The permission path must stop if membership is missing.

**Read** [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java). **Follow-up** — How would you demonstrate this in ProjectAuthorizationService with a negative control?

**Avoid** blind get calls.

</details>

### Q019 · Intermediate · Are records immutable?

<details><summary>Answer and follow-up</summary>

**Short answer** — Record components are final references.

**Reasoning** — BudgetedSections packages multiple related results without setters. Make a defensive copy to freeze membership and consider element mutability.

**Read** [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java). **Follow-up** — What about a mutable list component?

**Avoid** claiming deep immutability.

</details>

### Q020 · Advanced · What about a mutable list component?

<details><summary>Answer and follow-up</summary>

**Short answer** — Make a defensive copy to freeze membership and consider element mutability.

**Reasoning** — Record components are final references. BudgetedSections packages multiple related results without setters.

**Read** [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java). **Follow-up** — How would you demonstrate this in TokenBudgetManager with a negative control?

**Avoid** claiming deep immutability.

</details>

### Q021 · Beginner · Why enums here?

<details><summary>Answer and follow-up</summary>

**Short answer** — Named states bound the transition vocabulary.

**Reasoning** — EnumSet makes membership cheap and Map.copyOf freezes the outer mapping. The empty default denies transitions until explicitly mapped. Add a matrix test.

**Read** [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java). **Follow-up** — Can a new status silently gain permissions?

**Avoid** assuming ordinal order defines workflow.

</details>

### Q022 · Advanced · Can a new status silently gain permissions?

<details><summary>Answer and follow-up</summary>

**Short answer** — The empty default denies transitions until explicitly mapped. Add a matrix test.

**Reasoning** — Named states bound the transition vocabulary. EnumSet makes membership cheap and Map.copyOf freezes the outer mapping.

**Read** [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java). **Follow-up** — How would you demonstrate this in IncidentTransitionPolicy with a negative control?

**Avoid** assuming ordinal order defines workflow.

</details>

### Q023 · Intermediate · Which Java 21 feature is visible?

<details><summary>Answer and follow-up</summary>

**Short answer** — Thread.ofVirtual builds virtual worker threads.

**Reasoning** — A ThreadPoolExecutor still constrains work and CallerRunsPolicy shifts overload to the submitter. Virtual threads reduce waiting cost but leave database connections and Kafka limits finite.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — Does this remove the need for backpressure?

**Avoid** equating thread count with capacity.

</details>

### Q024 · Advanced · Does this remove the need for backpressure?

<details><summary>Answer and follow-up</summary>

**Short answer** — Virtual threads reduce waiting cost but leave database connections and Kafka limits finite.

**Reasoning** — Thread.ofVirtual builds virtual worker threads. A ThreadPoolExecutor still constrains work and CallerRunsPolicy shifts overload to the submitter.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — How would you demonstrate this in OutboxPublisherLifecycle with a negative control?

**Avoid** equating thread count with capacity.

</details>

### Q025 · Beginner · Why synchronize breaker methods?

<details><summary>Answer and follow-up</summary>

**Short answer** — A monitor serializes related state updates and provides visibility.

**Reasoning** — Multiple fields participate in allowCall and failure accounting. One atomic counter cannot protect an entire transition. Compare the single pollActive CAS in OutboxPublisherLifecycle.

**Read** [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). **Follow-up** — Could one AtomicInteger replace it?

**Avoid** assuming the monitor spans JVMs.

</details>

### Q026 · Advanced · Could one AtomicInteger replace it?

<details><summary>Answer and follow-up</summary>

**Short answer** — One atomic counter cannot protect an entire transition. Compare the single pollActive CAS in OutboxPublisherLifecycle.

**Reasoning** — A monitor serializes related state updates and provides visibility. Multiple fields participate in allowCall and failure accounting.

**Read** [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). **Follow-up** — How would you demonstrate this in CircuitBreakerState with a negative control?

**Avoid** assuming the monitor spans JVMs.

</details>

## Spring

### Q027 · Intermediate · Where does bootstrapping begin?

<details><summary>Answer and follow-up</summary>

**Short answer** — SpringApplication.run creates the application context.

**Reasoning** — The annotated root establishes component discovery beneath com.incidentiq. Import or explicitly scan it or injection can fail.

**Read** [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java). **Follow-up** — What if an adapter moves outside that tree?

**Avoid** assuming all classpath classes become beans.

</details>

### Q028 · Advanced · What if an adapter moves outside that tree?

<details><summary>Answer and follow-up</summary>

**Short answer** — Import or explicitly scan it or injection can fail.

**Reasoning** — SpringApplication.run creates the application context. The annotated root establishes component discovery beneath com.incidentiq.

**Read** [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java). **Follow-up** — How would you demonstrate this in IncidentIqApplication with a negative control?

**Avoid** assuming all classpath classes become beans.

</details>

### Q029 · Beginner · Why supply a clock bean?

<details><summary>Answer and follow-up</summary>

**Short answer** — The container owns a shared time dependency.

**Reasoning** — Constructor injection makes fixed-time unit tests possible. That branch bypasses the test clock. Exercise an exact expiry boundary.

**Read** [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java). **Follow-up** — What if a use case calls Instant.now directly?

**Avoid** sleep-based expiry tests.

</details>

### Q030 · Advanced · What if a use case calls Instant.now directly?

<details><summary>Answer and follow-up</summary>

**Short answer** — That branch bypasses the test clock. Exercise an exact expiry boundary.

**Reasoning** — The container owns a shared time dependency. Constructor injection makes fixed-time unit tests possible.

**Read** [ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java). **Follow-up** — How would you demonstrate this in ClockConfig with a negative control?

**Avoid** sleep-based expiry tests.

</details>

### Q031 · Intermediate · How are topic settings grouped?

<details><summary>Answer and follow-up</summary>

**Short answer** — Configuration properties bind external values to typed settings.

**Reasoning** — MessagingConfigAdapter exposes them behind an application boundary. Listener and producer activation still depend on configuration and wiring.

**Read** [MessagingProperties](../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingProperties.java). **Follow-up** — Does binding enable Kafka by itself?

**Avoid** assuming a property proves execution.

</details>

### Q032 · Advanced · Does binding enable Kafka by itself?

<details><summary>Answer and follow-up</summary>

**Short answer** — Listener and producer activation still depend on configuration and wiring.

**Reasoning** — Configuration properties bind external values to typed settings. MessagingConfigAdapter exposes them behind an application boundary.

**Read** [MessagingProperties](../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingProperties.java). **Follow-up** — How would you demonstrate this in MessagingProperties with a negative control?

**Avoid** assuming a property proves execution.

</details>

### Q033 · Beginner · Why check prod separately?

<details><summary>Answer and follow-up</summary>

**Short answer** — Deployment settings can be invalid despite successful binding.

**Reasoning** — A startup guard can reject unsafe combinations before traffic. Different keys and active beans require a separate production-profile check.

**Read** [ProductionConfigurationValidator](../../src/main/java/com/incidentiq/security/config/ProductionConfigurationValidator.java). **Follow-up** — Does a test-profile boot prove production readiness?

**Avoid** reusing ephemeral keys in production.

</details>

### Q034 · Advanced · Does a test-profile boot prove production readiness?

<details><summary>Answer and follow-up</summary>

**Short answer** — Different keys and active beans require a separate production-profile check.

**Reasoning** — Deployment settings can be invalid despite successful binding. A startup guard can reject unsafe combinations before traffic.

**Read** [ProductionConfigurationValidator](../../src/main/java/com/incidentiq/security/config/ProductionConfigurationValidator.java). **Follow-up** — How would you demonstrate this in ProductionConfigurationValidator with a negative control?

**Avoid** reusing ephemeral keys in production.

</details>

### Q035 · Intermediate · Where does auto-configuration end?

<details><summary>Answer and follow-up</summary>

**Short answer** — Explicit bean factories customize producer and listener behavior.

**Reasoning** — KafkaProperties supplies a base which the configuration overrides. The explicit consumer map sets false. Inspect the selected factory before trusting defaults.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — Who wins for auto commit?

**Avoid** assuming every listener uses one factory.

</details>

### Q036 · Advanced · Who wins for auto commit?

<details><summary>Answer and follow-up</summary>

**Short answer** — The explicit consumer map sets false. Inspect the selected factory before trusting defaults.

**Reasoning** — Explicit bean factories customize producer and listener behavior. KafkaProperties supplies a base which the configuration overrides.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — How would you demonstrate this in MessagingKafkaConfig with a negative control?

**Avoid** assuming every listener uses one factory.

</details>

### Q037 · Beginner · How does Spring choose single versus batch?

<details><summary>Answer and follow-up</summary>

**Short answer** — DispatcherServlet matches the method and mapped path.

**Reasoning** — The class prefix combines with an optional batch suffix. Conversion can fail before use-case validation. Exercise malformed JSON separately.

**Read** [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java). **Follow-up** — What if JSON cannot bind?

**Avoid** debugging only the repository.

</details>

### Q038 · Advanced · What if JSON cannot bind?

<details><summary>Answer and follow-up</summary>

**Short answer** — Conversion can fail before use-case validation. Exercise malformed JSON separately.

**Reasoning** — DispatcherServlet matches the method and mapped path. The class prefix combines with an optional batch suffix.

**Read** [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java). **Follow-up** — How would you demonstrate this in LogIngestionController with a negative control?

**Avoid** debugging only the repository.

</details>

### Q039 · Intermediate · What centralizes error translation?

<details><summary>Answer and follow-up</summary>

**Short answer** — Controller advice maps MVC exceptions into HTTP responses.

**Reasoning** — A shared ProblemDetail shape gives clients a consistent contract. Security filters can finish before MVC. Inspect entry points and access-denied handlers.

**Read** [GlobalExceptionHandler](../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java). **Follow-up** — Will it handle all authentication failures?

**Avoid** assuming a single error path.

</details>

### Q040 · Advanced · Will it handle all authentication failures?

<details><summary>Answer and follow-up</summary>

**Short answer** — Security filters can finish before MVC. Inspect entry points and access-denied handlers.

**Reasoning** — Controller advice maps MVC exceptions into HTTP responses. A shared ProblemDetail shape gives clients a consistent contract.

**Read** [GlobalExceptionHandler](../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java). **Follow-up** — How would you demonstrate this in GlobalExceptionHandler with a negative control?

**Avoid** assuming a single error path.

</details>

### Q041 · Beginner · Where is the atomic boundary?

<details><summary>Answer and follow-up</summary>

**Short answer** — A proxied transactional method wraps persistence and enqueue.

**Reasoning** — Participating database writes can roll back together on a runtime failure. Calling another method on this bypasses fresh proxy advice. Extract a collaborating bean for distinct propagation.

**Read** [LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java). **Follow-up** — What about self-invocation?

**Avoid** claiming Kafka participates in JDBC.

</details>

### Q042 · Advanced · What about self-invocation?

<details><summary>Answer and follow-up</summary>

**Short answer** — Calling another method on this bypasses fresh proxy advice. Extract a collaborating bean for distinct propagation.

**Reasoning** — A proxied transactional method wraps persistence and enqueue. Participating database writes can roll back together on a runtime failure.

**Read** [LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java). **Follow-up** — How would you demonstrate this in LogIngestionService with a negative control?

**Avoid** claiming Kafka participates in JDBC.

</details>

### Q043 · Intermediate · Why a separate transaction for last use?

<details><summary>Answer and follow-up</summary>

**Short answer** — REQUIRES_NEW suspends the verification transaction.

**Reasoning** — The touch can write independently of a read-only outer scope. Concurrent outer transactions can exhaust the pool. The age threshold reduces touches.

**Read** [ServiceCredentialPersistenceAdapter](../../src/main/java/com/incidentiq/service/infrastructure/persistence/adapter/ServiceCredentialPersistenceAdapter.java). **Follow-up** — What if every request needs a second connection?

**Avoid** treating readOnly as nested write permission.

</details>

### Q044 · Advanced · What if every request needs a second connection?

<details><summary>Answer and follow-up</summary>

**Short answer** — Concurrent outer transactions can exhaust the pool. The age threshold reduces touches.

**Reasoning** — REQUIRES_NEW suspends the verification transaction. The touch can write independently of a read-only outer scope.

**Read** [ServiceCredentialPersistenceAdapter](../../src/main/java/com/incidentiq/service/infrastructure/persistence/adapter/ServiceCredentialPersistenceAdapter.java). **Follow-up** — How would you demonstrate this in ServiceCredentialPersistenceAdapter with a negative control?

**Avoid** treating readOnly as nested write permission.

</details>

### Q045 · Beginner · How is polling stopped?

<details><summary>Answer and follow-up</summary>

**Short answer** — Lifecycle methods gate work and shut down the executor.

**Reasoning** — The component waits a bounded time then requests forced shutdown. Uncertain sends still need lease recovery and replay protection.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — Can shutdown guarantee every send finishes?

**Avoid** assuming interruption retracts a send.

</details>

### Q046 · Advanced · Can shutdown guarantee every send finishes?

<details><summary>Answer and follow-up</summary>

**Short answer** — Uncertain sends still need lease recovery and replay protection.

**Reasoning** — Lifecycle methods gate work and shut down the executor. The component waits a bounded time then requests forced shutdown.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — How would you demonstrate this in OutboxPublisherLifecycle with a negative control?

**Avoid** assuming interruption retracts a send.

</details>

### Q047 · Intermediate · What makes indexing asynchronous?

<details><summary>Answer and follow-up</summary>

**Short answer** — Scheduled polling executes pending work outside the upload request.

**Reasoning** — A fixed delay separates invocations on a scheduler. Durability comes from job rows. An executor alone loses pending work on process death.

**Read** [BoundedIndexingWorkerScheduler](../../src/main/java/com/incidentiq/rag/infrastructure/scheduler/BoundedIndexingWorkerScheduler.java). **Follow-up** — Is this equivalent to durable @Async?

**Avoid** assuming annotations persist jobs.

</details>

### Q048 · Advanced · Is this equivalent to durable @Async?

<details><summary>Answer and follow-up</summary>

**Short answer** — Durability comes from job rows. An executor alone loses pending work on process death.

**Reasoning** — Scheduled polling executes pending work outside the upload request. A fixed delay separates invocations on a scheduler.

**Read** [BoundedIndexingWorkerScheduler](../../src/main/java/com/incidentiq/rag/infrastructure/scheduler/BoundedIndexingWorkerScheduler.java). **Follow-up** — How would you demonstrate this in BoundedIndexingWorkerScheduler with a negative control?

**Avoid** assuming annotations persist jobs.

</details>

### Q049 · Beginner · Which health group includes the database?

<details><summary>Answer and follow-up</summary>

**Short answer** — Readiness includes readinessState and db in the base profile.

**Reasoning** — Liveness checks process state separately. Check effective overrides and backlog policy first. Restarting healthy workers cannot restore a broker.

**Read** [application.yml](../../src/main/resources/application.yml). **Follow-up** — Should a Kafka outage restart all pods or processes?

**Avoid** confusing liveness with dependencies.

</details>

### Q050 · Advanced · Should a Kafka outage restart all pods or processes?

<details><summary>Answer and follow-up</summary>

**Short answer** — Check effective overrides and backlog policy first. Restarting healthy workers cannot restore a broker.

**Reasoning** — Readiness includes readinessState and db in the base profile. Liveness checks process state separately.

**Read** [application.yml](../../src/main/resources/application.yml). **Follow-up** — How would you demonstrate this in application.yml with a negative control?

**Avoid** confusing liveness with dependencies.

</details>

### Q051 · Intermediate · Why bind request DTOs?

<details><summary>Answer and follow-up</summary>

**Short answer** — A transport contract isolates HTTP from commands.

**Reasoning** — Bean validation and domain checks serve different stages. Only authorization against the requested resource can do that.

**Read** [AuthController](../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java). **Follow-up** — Can validation prove project membership?

**Avoid** using field validity as access control.

</details>

### Q052 · Advanced · Can validation prove project membership?

<details><summary>Answer and follow-up</summary>

**Short answer** — Only authorization against the requested resource can do that.

**Reasoning** — A transport contract isolates HTTP from commands. Bean validation and domain checks serve different stages.

**Read** [AuthController](../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java). **Follow-up** — How would you demonstrate this in AuthController with a negative control?

**Avoid** using field validity as access control.

</details>

## Security

### Q053 · Beginner · Where does plaintext become a verifier?

<details><summary>Answer and follow-up</summary>

**Short answer** — Registration encodes the password before User.register.

**Reasoning** — The adapter isolates the password algorithm and stored format. Authentication needs matching only. Recoverable plaintext increases exposure.

**Read** [RegisterUserService](../../src/main/java/com/incidentiq/auth/application/usecase/RegisterUserService.java). **Follow-up** — Why not reversible encryption?

**Avoid** logging the raw request.

</details>

### Q054 · Advanced · Why not reversible encryption?

<details><summary>Answer and follow-up</summary>

**Short answer** — Authentication needs matching only. Recoverable plaintext increases exposure.

**Reasoning** — Registration encodes the password before User.register. The adapter isolates the password algorithm and stored format.

**Read** [RegisterUserService](../../src/main/java/com/incidentiq/auth/application/usecase/RegisterUserService.java). **Follow-up** — How would you demonstrate this in RegisterUserService with a negative control?

**Avoid** logging the raw request.

</details>

### Q055 · Intermediate · Why verify a dummy hash?

<details><summary>Answer and follow-up</summary>

**Short answer** — Unknown accounts still incur password work.

**Reasoning** — This reduces an obvious timing difference alongside generic invalid credentials. Database and account-state branches still differ. Compare result shapes as well.

**Read** [LoginService](../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java). **Follow-up** — Does this guarantee constant endpoint timing?

**Avoid** claiming timing immunity.

</details>

### Q056 · Advanced · Does this guarantee constant endpoint timing?

<details><summary>Answer and follow-up</summary>

**Short answer** — Database and account-state branches still differ. Compare result shapes as well.

**Reasoning** — Unknown accounts still incur password work. This reduces an obvious timing difference alongside generic invalid credentials.

**Read** [LoginService](../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java). **Follow-up** — How would you demonstrate this in LoginService with a negative control?

**Avoid** claiming timing immunity.

</details>

### Q057 · Beginner · What makes a bearer token trustworthy?

<details><summary>Answer and follow-up</summary>

**Short answer** — RSA verification binds the encoded header and claims to the signature.

**Reasoning** — The decoder also checks intended audience and issuer requirements. Base64url is reversible. Keep secrets out of claims.

**Read** [JwtConfig](../../src/main/java/com/incidentiq/security/config/JwtConfig.java). **Follow-up** — Can a client read the payload?

**Avoid** confusing signing with encryption.

</details>

### Q058 · Advanced · Can a client read the payload?

<details><summary>Answer and follow-up</summary>

**Short answer** — Base64url is reversible. Keep secrets out of claims.

**Reasoning** — RSA verification binds the encoded header and claims to the signature. The decoder also checks intended audience and issuer requirements.

**Read** [JwtConfig](../../src/main/java/com/incidentiq/security/config/JwtConfig.java). **Follow-up** — How would you demonstrate this in JwtConfig with a negative control?

**Avoid** confusing signing with encryption.

</details>

### Q059 · Intermediate · Why lock the refresh row?

<details><summary>Answer and follow-up</summary>

**Short answer** — Rotation consumes a single-use credential under a database lock.

**Reasoning** — A second exchange can see the used state and revoke the family. Throwing an authentication error must preserve defensive revocations. Verify the listed types.

**Read** [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java). **Follow-up** — Why noRollbackFor on selected errors?

**Avoid** rolling back reuse handling.

</details>

### Q060 · Advanced · Why noRollbackFor on selected errors?

<details><summary>Answer and follow-up</summary>

**Short answer** — Throwing an authentication error must preserve defensive revocations. Verify the listed types.

**Reasoning** — Rotation consumes a single-use credential under a database lock. A second exchange can see the used state and revoke the family.

**Read** [RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java). **Follow-up** — How would you demonstrate this in RefreshTokenService with a negative control?

**Avoid** rolling back reuse handling.

</details>

### Q061 · Beginner · Why share refreshPromise?

<details><summary>Answer and follow-up</summary>

**Short answer** — Concurrent 401s in one JS runtime can share one exchange.

**Reasoning** — This reduces accidental family reuse during parallel requests. A module variable does not coordinate other contexts and sessionStorage is script-readable.

**Read** [apiClient.ts](../../frontend/src/lib/apiClient.ts). **Follow-up** — What happens across tabs?

**Avoid** claiming XSS protection from tab scope.

</details>

### Q062 · Advanced · What happens across tabs?

<details><summary>Answer and follow-up</summary>

**Short answer** — A module variable does not coordinate other contexts and sessionStorage is script-readable.

**Reasoning** — Concurrent 401s in one JS runtime can share one exchange. This reduces accidental family reuse during parallel requests.

**Read** [apiClient.ts](../../frontend/src/lib/apiClient.ts). **Follow-up** — How would you demonstrate this in apiClient.ts with a negative control?

**Avoid** claiming XSS protection from tab scope.

</details>

### Q063 · Intermediate · How are machines separated from humans?

<details><summary>Answer and follow-up</summary>

**Short answer** — The ordered ingestion chain requires INGESTION_SERVICE.

**Reasoning** — Management endpoints use bearer authentication and global roles. The first matching chain controls that route. Verify with the wrong credential type.

**Read** [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java). **Follow-up** — Does a valid bearer JWT grant ingestion?

**Avoid** assuming chains accumulate permissions.

</details>

### Q064 · Advanced · Does a valid bearer JWT grant ingestion?

<details><summary>Answer and follow-up</summary>

**Short answer** — The first matching chain controls that route. Verify with the wrong credential type.

**Reasoning** — The ordered ingestion chain requires INGESTION_SERVICE. Management endpoints use bearer authentication and global roles.

**Read** [SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java). **Follow-up** — How would you demonstrate this in SecurityConfig with a negative control?

**Avoid** assuming chains accumulate permissions.

</details>

### Q065 · Beginner · How do you prevent IDOR?

<details><summary>Answer and follow-up</summary>

**Short answer** — Look up membership for the specific project and actor.

**Reasoning** — Check ProjectPermission against the member role before scoped reads. Use combined object and project lookup even after membership succeeds.

**Read** [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java). **Follow-up** — What if the incident belongs to another project?

**Avoid** relying on hard-to-guess UUIDs.

</details>

### Q066 · Advanced · What if the incident belongs to another project?

<details><summary>Answer and follow-up</summary>

**Short answer** — Use combined object and project lookup even after membership succeeds.

**Reasoning** — Look up membership for the specific project and actor. Check ProjectPermission against the member role before scoped reads.

**Read** [ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java). **Follow-up** — How would you demonstrate this in ProjectAuthorizationService with a negative control?

**Avoid** relying on hard-to-guess UUIDs.

</details>

### Q067 · Intermediate · Why split the service key?

<details><summary>Answer and follow-up</summary>

**Short answer** — The identifier selects a row and the random secret proves possession.

**Reasoning** — Production HMAC uses a separate secret and MessageDigest.isEqual compares verifiers. A changed key cannot reproduce old hashes without a migration or credential reissue.

**Read** [SecureServiceCredentialCryptoAdapter](../../src/main/java/com/incidentiq/service/infrastructure/credential/SecureServiceCredentialCryptoAdapter.java). **Follow-up** — How does HMAC key rotation affect stored hashes?

**Avoid** saving raw service keys.

</details>

### Q068 · Advanced · How does HMAC key rotation affect stored hashes?

<details><summary>Answer and follow-up</summary>

**Short answer** — A changed key cannot reproduce old hashes without a migration or credential reissue.

**Reasoning** — The identifier selects a row and the random secret proves possession. Production HMAC uses a separate secret and MessageDigest.isEqual compares verifiers.

**Read** [SecureServiceCredentialCryptoAdapter](../../src/main/java/com/incidentiq/service/infrastructure/credential/SecureServiceCredentialCryptoAdapter.java). **Follow-up** — How would you demonstrate this in SecureServiceCredentialCryptoAdapter with a negative control?

**Avoid** saving raw service keys.

</details>

### Q069 · Beginner · How does rotation avoid two successors?

<details><summary>Answer and follow-up</summary>

**Short answer** — A pessimistic lookup serializes competing rotations.

**Reasoning** — The old credential is revoked inside the change transaction. Revoked credentials fail usability checks. Plan client cutover and verify failures.

**Read** [ServiceCredentialService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java). **Follow-up** — Will an old producer keep working?

**Avoid** assuming a grace period.

</details>

### Q070 · Advanced · Will an old producer keep working?

<details><summary>Answer and follow-up</summary>

**Short answer** — Revoked credentials fail usability checks. Plan client cutover and verify failures.

**Reasoning** — A pessimistic lookup serializes competing rotations. The old credential is revoked inside the change transaction.

**Read** [ServiceCredentialService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java). **Follow-up** — How would you demonstrate this in ServiceCredentialService with a negative control?

**Avoid** assuming a grace period.

</details>

### Q071 · Intermediate · Why validate outbound hosts?

<details><summary>Answer and follow-up</summary>

**Short answer** — Server-side callbacks could otherwise target internal services.

**Reasoning** — The validator checks scheme, user info and restricted addresses with configurable DNS checks. Network egress policy and redirect handling remain important because destinations can change.

**Read** [WebhookUrlValidator](../../src/main/java/com/incidentiq/notification/domain/service/WebhookUrlValidator.java). **Follow-up** — Is URL validation sufficient?

**Avoid** equating a valid URI with a safe destination.

</details>

### Q072 · Advanced · Is URL validation sufficient?

<details><summary>Answer and follow-up</summary>

**Short answer** — Network egress policy and redirect handling remain important because destinations can change.

**Reasoning** — Server-side callbacks could otherwise target internal services. The validator checks scheme, user info and restricted addresses with configurable DNS checks.

**Read** [WebhookUrlValidator](../../src/main/java/com/incidentiq/notification/domain/service/WebhookUrlValidator.java). **Follow-up** — How would you demonstrate this in WebhookUrlValidator with a negative control?

**Avoid** equating a valid URI with a safe destination.

</details>

## Patterns

### Q073 · Beginner · How does a registry differ from a strategy?

<details><summary>Answer and follow-up</summary>

**Short answer** — A registry finds the implementation by rule type.

**Reasoning** — The selected strategy evaluates the window without a central calculation switch. It centralizes lookup and accepts a list for tests. It adds indirection for a small fixed set.

**Read** [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java). **Follow-up** — Why keep a registry over a switch?

**Avoid** assuming registration provides event data.

</details>

### Q074 · Advanced · Why keep a registry over a switch?

<details><summary>Answer and follow-up</summary>

**Short answer** — It centralizes lookup and accepts a list for tests. It adds indirection for a small fixed set.

**Reasoning** — A registry finds the implementation by rule type. The selected strategy evaluates the window without a central calculation switch.

**Read** [DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java). **Follow-up** — How would you demonstrate this in DetectionStrategyRegistry with a negative control?

**Avoid** assuming registration provides event data.

</details>

### Q075 · Intermediate · Why centralize creation in a factory?

<details><summary>Answer and follow-up</summary>

**Short answer** — One construction path can enforce validation and normalization.

**Reasoning** — Both ingestion shapes need the same domain representation. Every caller would need to supply already normalized fields or duplicate orchestration.

**Read** [LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java). **Follow-up** — What would a plain constructor cost?

**Avoid** calling every constructor a factory pattern.

</details>

### Q076 · Advanced · What would a plain constructor cost?

<details><summary>Answer and follow-up</summary>

**Short answer** — Every caller would need to supply already normalized fields or duplicate orchestration.

**Reasoning** — One construction path can enforce validation and normalization. Both ingestion shapes need the same domain representation.

**Read** [LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java). **Follow-up** — How would you demonstrate this in LogEventFactory with a negative control?

**Avoid** calling every constructor a factory pattern.

</details>

### Q077 · Beginner · Where is a builder useful?

<details><summary>Answer and follow-up</summary>

**Short answer** — Named steps assemble provider options.

**Reasoning** — The adapter can add optional tool callbacks before building the model. Optional parameters are harder to read positionally. A builder still needs valid combinations.

**Read** [OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java). **Follow-up** — Why avoid one huge constructor?

**Avoid** confusing builder with model selection.

</details>

### Q078 · Advanced · Why avoid one huge constructor?

<details><summary>Answer and follow-up</summary>

**Short answer** — Optional parameters are harder to read positionally. A builder still needs valid combinations.

**Reasoning** — Named steps assemble provider options. The adapter can add optional tool callbacks before building the model.

**Read** [OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java). **Follow-up** — How would you demonstrate this in OpenAiProviderAdapter with a negative control?

**Avoid** confusing builder with model selection.

</details>

### Q079 · Intermediate · What is the repository boundary?

<details><summary>Answer and follow-up</summary>

**Short answer** — UserRepositoryPort describes domain operations.

**Reasoning** — An adapter maps between persistence and domain representations. Direct JPA is shorter but couples callers to lazy loading and storage types.

**Read** [UserPersistenceAdapter](../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java). **Follow-up** — Why not expose JPA everywhere?

**Avoid** calling every domain object a JPA entity.

</details>

### Q080 · Advanced · Why not expose JPA everywhere?

<details><summary>Answer and follow-up</summary>

**Short answer** — Direct JPA is shorter but couples callers to lazy loading and storage types.

**Reasoning** — UserRepositoryPort describes domain operations. An adapter maps between persistence and domain representations.

**Read** [UserPersistenceAdapter](../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java). **Follow-up** — How would you demonstrate this in UserPersistenceAdapter with a negative control?

**Avoid** calling every domain object a JPA entity.

</details>

### Q081 · Beginner · Where is the observer style visible?

<details><summary>Answer and follow-up</summary>

**Short answer** — An EventListener reacts to a recovery fact.

**Reasoning** — Spring dispatch decouples the emitter from the incident use case. In-process delivery alone provides no replay log. Use a durable event for independent recovery.

**Read** [DetectionEpisodeRecoveryEventListener](../../src/main/java/com/incidentiq/incident/infrastructure/messaging/DetectionEpisodeRecoveryEventListener.java). **Follow-up** — Does this have Kafka durability?

**Avoid** assuming asynchronous dispatch.

</details>

### Q082 · Advanced · Does this have Kafka durability?

<details><summary>Answer and follow-up</summary>

**Short answer** — In-process delivery alone provides no replay log. Use a durable event for independent recovery.

**Reasoning** — An EventListener reacts to a recovery fact. Spring dispatch decouples the emitter from the incident use case.

**Read** [DetectionEpisodeRecoveryEventListener](../../src/main/java/com/incidentiq/incident/infrastructure/messaging/DetectionEpisodeRecoveryEventListener.java). **Follow-up** — How would you demonstrate this in DetectionEpisodeRecoveryEventListener with a negative control?

**Avoid** assuming asynchronous dispatch.

</details>

### Q083 · Intermediate · Which chain handles raw input?

<details><summary>Answer and follow-up</summary>

**Short answer** — A list of rules applies successive checks.

**Reasoning** — The default chain composes specialized validators in order. It is a validation pipeline. Several checks can run on one input unlike first-handler-wins routing.

**Read** [LogValidationChain](../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationChain.java). **Follow-up** — Is this classic exclusive dispatch?

**Avoid** reordering without testing the first error.

</details>

### Q084 · Advanced · Is this classic exclusive dispatch?

<details><summary>Answer and follow-up</summary>

**Short answer** — It is a validation pipeline. Several checks can run on one input unlike first-handler-wins routing.

**Reasoning** — A list of rules applies successive checks. The default chain composes specialized validators in order.

**Read** [LogValidationChain](../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationChain.java). **Follow-up** — How would you demonstrate this in LogValidationChain with a negative control?

**Avoid** reordering without testing the first error.

</details>

### Q085 · Beginner · What makes the dashboard facade-like?

<details><summary>Answer and follow-up</summary>

**Short answer** — It presents use-case operations over project checks and queries.

**Reasoning** — Clients receive a composed read view through a smaller surface. Only after measuring costly aggregate reads. Precomputation adds staleness and repair obligations.

**Read** [DashboardAggregationService](../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java). **Follow-up** — When is a separate read store justified?

**Avoid** claiming full CQRS infrastructure.

</details>

### Q086 · Advanced · When is a separate read store justified?

<details><summary>Answer and follow-up</summary>

**Short answer** — Only after measuring costly aggregate reads. Precomputation adds staleness and repair obligations.

**Reasoning** — It presents use-case operations over project checks and queries. Clients receive a composed read view through a smaller surface.

**Read** [DashboardAggregationService](../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java). **Follow-up** — How would you demonstrate this in DashboardAggregationService with a negative control?

**Avoid** claiming full CQRS infrastructure.

</details>

### Q087 · Intermediate · Why adapt domain publication?

<details><summary>Answer and follow-up</summary>

**Short answer** — The adapter translates an ingestion event into an enqueue command.

**Reasoning** — The ingestion service need not know broker serialization. Direct send removes polling latency but opens a dual-write gap.

**Read** [OutboxIngestionEventPublisherAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/messaging/OutboxIngestionEventPublisherAdapter.java). **Follow-up** — Could you send directly?

**Avoid** assuming enqueue means delivered.

</details>

### Q088 · Advanced · Could you send directly?

<details><summary>Answer and follow-up</summary>

**Short answer** — Direct send removes polling latency but opens a dual-write gap.

**Reasoning** — The adapter translates an ingestion event into an enqueue command. The ingestion service need not know broker serialization.

**Read** [OutboxIngestionEventPublisherAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/messaging/OutboxIngestionEventPublisherAdapter.java). **Follow-up** — How would you demonstrate this in OutboxIngestionEventPublisherAdapter with a negative control?

**Avoid** assuming enqueue means delivered.

</details>

### Q089 · Beginner · How do idempotent consumers work?

<details><summary>Answer and follow-up</summary>

**Short answer** — Persist a group-specific event identity once.

**Reasoning** — A unique claim gates the associated transactional effect. After receipt cleanup or under a different group. Domain uniqueness may still protect specific writes.

**Read** [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java). **Follow-up** — When can replay repeat an effect?

**Avoid** thinking receipts deduplicate email.

</details>

### Q090 · Advanced · When can replay repeat an effect?

<details><summary>Answer and follow-up</summary>

**Short answer** — After receipt cleanup or under a different group. Domain uniqueness may still protect specific writes.

**Reasoning** — Persist a group-specific event identity once. A unique claim gates the associated transactional effect.

**Read** [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcConsumerReceiptRepositoryAdapter with a negative control?

**Avoid** thinking receipts deduplicate email.

</details>

### Q091 · Intermediate · What loads a cache miss?

<details><summary>Answer and follow-up</summary>

**Short answer** — A supplied loader reads the authoritative source.

**Reasoning** — A lock and second lookup reduce repeated local loads. Write-through adds another synchronous failure path. Cache-aside accepts stale intervals.

**Read** [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java). **Follow-up** — Why avoid write-through here?

**Avoid** assuming no stale reads.

</details>

### Q092 · Advanced · Why avoid write-through here?

<details><summary>Answer and follow-up</summary>

**Short answer** — Write-through adds another synchronous failure path. Cache-aside accepts stale intervals.

**Reasoning** — A supplied loader reads the authoritative source. A lock and second lookup reduce repeated local loads.

**Read** [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java). **Follow-up** — How would you demonstrate this in RedisCacheAsideAdapter with a negative control?

**Avoid** assuming no stale reads.

</details>

### Q093 · Beginner · Why separate a breaker from retries?

<details><summary>Answer and follow-up</summary>

**Short answer** — A breaker rejects calls when recent outcomes indicate trouble.

**Reasoning** — Retries instead repeat selected attempts and can amplify load. Local decisions avoid a dependency but different replicas can disagree.

**Read** [UnifiedCircuitBreakerAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/circuitbreaker/UnifiedCircuitBreakerAdapter.java). **Follow-up** — Why keep state local?

**Avoid** calling the breaker a global limit.

</details>

### Q094 · Advanced · Why keep state local?

<details><summary>Answer and follow-up</summary>

**Short answer** — Local decisions avoid a dependency but different replicas can disagree.

**Reasoning** — A breaker rejects calls when recent outcomes indicate trouble. Retries instead repeat selected attempts and can amplify load.

**Read** [UnifiedCircuitBreakerAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/circuitbreaker/UnifiedCircuitBreakerAdapter.java). **Follow-up** — How would you demonstrate this in UnifiedCircuitBreakerAdapter with a negative control?

**Avoid** calling the breaker a global limit.

</details>

### Q095 · Intermediate · How does optimistic locking differ from row claiming?

<details><summary>Answer and follow-up</summary>

**Short answer** — The update checks an expected version while writing.

**Reasoning** — A stale editor loses the update without holding a lock during human work. Short serialized operations such as credential rotation benefit from locking before deriving a successor.

**Read** [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java). **Follow-up** — When prefer pessimistic locking?

**Avoid** blindly retrying stale edits.

</details>

### Q096 · Advanced · When prefer pessimistic locking?

<details><summary>Answer and follow-up</summary>

**Short answer** — Short serialized operations such as credential rotation benefit from locking before deriving a successor.

**Reasoning** — The update checks an expected version while writing. A stale editor loses the update without holding a lock during human work.

**Read** [JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcIncidentRepositoryAdapter with a negative control?

**Avoid** blindly retrying stale edits.

</details>

### Q097 · Beginner · How does a bulkhead isolate a provider?

<details><summary>Answer and follow-up</summary>

**Short answer** — It constrains concurrent execution around a slow dependency.

**Reasoning** — Timeouts limit waiting while isolation bounds simultaneous pressure. Many requests can pile up within one timeout. Limit concurrency as well.

**Read** [ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java). **Follow-up** — Could a timeout alone do that?

**Avoid** assuming cancellation stops remote work.

</details>

### Q098 · Advanced · Could a timeout alone do that?

<details><summary>Answer and follow-up</summary>

**Short answer** — Many requests can pile up within one timeout. Limit concurrency as well.

**Reasoning** — It constrains concurrent execution around a slow dependency. Timeouts limit waiting while isolation bounds simultaneous pressure.

**Read** [ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java). **Follow-up** — How would you demonstrate this in ProviderResilienceGuard with a negative control?

**Avoid** assuming cancellation stops remote work.

</details>

## PostgreSQL

### Q099 · Intermediate · What anchors account integrity?

<details><summary>Answer and follow-up</summary>

**Short answer** — Schema keys and constraints arbitrate concurrent writes.

**Reasoning** — A preliminary existence query cannot reserve a missing identity. Both can pass a read. Test the uniqueness failure at insertion or flush.

**Read** [V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql). **Follow-up** — How do two registrations race?

**Avoid** treating a read as a lock.

</details>

### Q100 · Advanced · How do two registrations race?

<details><summary>Answer and follow-up</summary>

**Short answer** — Both can pass a read. Test the uniqueness failure at insertion or flush.

**Reasoning** — Schema keys and constraints arbitrate concurrent writes. A preliminary existence query cannot reserve a missing identity.

**Read** [V1__init_auth_schema.sql](../../src/main/resources/db/migration/V1__init_auth_schema.sql). **Follow-up** — How would you demonstrate this in V1__init_auth_schema.sql with a negative control?

**Avoid** treating a read as a lock.

</details>

### Q101 · Beginner · Why a locking session read?

<details><summary>Answer and follow-up</summary>

**Short answer** — Concurrent sessions must agree on the current token state.

**Reasoning** — An ordinary snapshot permits two readers of the same unused state. Separate replicas lack shared monitors. Use the same database transaction for check and mutation.

**Read** [RefreshTokenPersistenceAdapter](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/adapter/RefreshTokenPersistenceAdapter.java). **Follow-up** — Would JVM synchronization suffice?

**Avoid** releasing the lock before rotation.

</details>

### Q102 · Advanced · Would JVM synchronization suffice?

<details><summary>Answer and follow-up</summary>

**Short answer** — Separate replicas lack shared monitors. Use the same database transaction for check and mutation.

**Reasoning** — Concurrent sessions must agree on the current token state. An ordinary snapshot permits two readers of the same unused state.

**Read** [RefreshTokenPersistenceAdapter](../../src/main/java/com/incidentiq/auth/infrastructure/persistence/adapter/RefreshTokenPersistenceAdapter.java). **Follow-up** — How would you demonstrate this in RefreshTokenPersistenceAdapter with a negative control?

**Avoid** releasing the lock before rotation.

</details>

### Q103 · Intermediate · Why use JDBC for logging?

<details><summary>Answer and follow-up</summary>

**Short answer** — Explicit statements control batch shape and conflict behavior.

**Reasoning** — The adapter can distinguish inserted data from duplicates without managing an entity graph. Bound statement parameters, memory and lock duration. Measure before tuning.

**Read** [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java). **Follow-up** — What limits a giant batch?

**Avoid** assuming larger batches always win.

</details>

### Q104 · Advanced · What limits a giant batch?

<details><summary>Answer and follow-up</summary>

**Short answer** — Bound statement parameters, memory and lock duration. Measure before tuning.

**Reasoning** — Explicit statements control batch shape and conflict behavior. The adapter can distinguish inserted data from duplicates without managing an entity graph.

**Read** [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcLogEventRepositoryAdapter with a negative control?

**Avoid** assuming larger batches always win.

</details>

### Q105 · Beginner · Why paginate by cursor?

<details><summary>Answer and follow-up</summary>

**Short answer** — Continue from ordered values rather than skipping an increasing prefix.

**Reasoning** — The timestamp and ID provide a stable tie-breaker. A new earlier page item can be missed during traversal. A cursor is not a frozen snapshot.

**Read** [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java). **Follow-up** — What if records arrive between pages?

**Avoid** ordering only by time.

</details>

### Q106 · Advanced · What if records arrive between pages?

<details><summary>Answer and follow-up</summary>

**Short answer** — A new earlier page item can be missed during traversal. A cursor is not a frozen snapshot.

**Reasoning** — Continue from ordered values rather than skipping an increasing prefix. The timestamp and ID provide a stable tie-breaker.

**Read** [JdbcLogSearchAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java). **Follow-up** — How would you demonstrate this in JdbcLogSearchAdapter with a negative control?

**Avoid** ordering only by time.

</details>

### Q107 · Intermediate · What does SKIP LOCKED buy?

<details><summary>Answer and follow-up</summary>

**Short answer** — Workers can claim different available rows without queuing behind the same head.

**Reasoning** — The ordered selection is for work distribution. Yes, locks and concurrent sends relax global order. Preserve per-aggregate sequence if required.

**Read** [JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java). **Follow-up** — Can a later record publish first?

**Avoid** calling this strict FIFO.

</details>

### Q108 · Advanced · Can a later record publish first?

<details><summary>Answer and follow-up</summary>

**Short answer** — Yes, locks and concurrent sends relax global order. Preserve per-aggregate sequence if required.

**Reasoning** — Workers can claim different available rows without queuing behind the same head. The ordered selection is for work distribution.

**Read** [JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcOutboxRepositoryAdapter with a negative control?

**Avoid** calling this strict FIFO.

</details>

### Q109 · Beginner · Why JSONB in the outbox?

<details><summary>Answer and follow-up</summary>

**Short answer** — Event payloads vary while routing and status fields remain relational.

**Reasoning** — PostgreSQL stores structured values alongside searchable columns. Index only demonstrated predicates. Extra indexes add write cost.

**Read** [V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql). **Follow-up** — Should every payload field be indexed?

**Avoid** assuming JSONB preserves byte representation.

</details>

### Q110 · Advanced · Should every payload field be indexed?

<details><summary>Answer and follow-up</summary>

**Short answer** — Index only demonstrated predicates. Extra indexes add write cost.

**Reasoning** — Event payloads vary while routing and status fields remain relational. PostgreSQL stores structured values alongside searchable columns.

**Read** [V5__init_messaging_and_outbox_schema.sql](../../src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql). **Follow-up** — How would you demonstrate this in V5__init_messaging_and_outbox_schema.sql with a negative control?

**Avoid** assuming JSONB preserves byte representation.

</details>

### Q111 · Intermediate · Why lock group state?

<details><summary>Answer and follow-up</summary>

**Short answer** — Two samples can otherwise derive two episode decisions from the same predecessor.

**Reasoning** — The engine orders rules before obtaining state locks. Other paths can acquire different resources. Retry the entire aborted transaction safely.

**Read** [JdbcDetectionStateRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionStateRepositoryAdapter.java). **Follow-up** — Can ordering eliminate all deadlocks?

**Avoid** retrying only its final SQL.

</details>

### Q112 · Advanced · Can ordering eliminate all deadlocks?

<details><summary>Answer and follow-up</summary>

**Short answer** — Other paths can acquire different resources. Retry the entire aborted transaction safely.

**Reasoning** — Two samples can otherwise derive two episode decisions from the same predecessor. The engine orders rules before obtaining state locks.

**Read** [JdbcDetectionStateRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionStateRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcDetectionStateRepositoryAdapter with a negative control?

**Avoid** retrying only its final SQL.

</details>

### Q113 · Beginner · What supports keyword retrieval?

<details><summary>Answer and follow-up</summary>

**Short answer** — A generated search vector feeds a full-text predicate.

**Reasoning** — The V9 GIN index can support membership while ranking still needs computation. ILIKE with leading wildcards has different access needs. Inspect actual plans for the combined predicate.

**Read** [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java). **Follow-up** — What about substring matching?

**Avoid** claiming GIN accelerates every branch.

</details>

### Q114 · Advanced · What about substring matching?

<details><summary>Answer and follow-up</summary>

**Short answer** — ILIKE with leading wildcards has different access needs. Inspect actual plans for the combined predicate.

**Reasoning** — A generated search vector feeds a full-text predicate. The V9 GIN index can support membership while ranking still needs computation.

**Read** [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcKnowledgeRepositoryAdapter with a negative control?

**Avoid** claiming GIN accelerates every branch.

</details>

### Q115 · Intermediate · How would you validate a composite index?

<details><summary>Answer and follow-up</summary>

**Short answer** — Match equality prefixes, ranges and sort order to the concrete query.

**Reasoning** — A suitable access path can avoid scanning unrelated tenants. Small or low-selectivity inputs can favor it. Compare estimates and actual buffers on a fixture.

**Read** [V11__phase11_performance_indexes.sql](../../src/main/resources/db/migration/V11__phase11_performance_indexes.sql). **Follow-up** — What if the planner chooses a sequential scan?

**Avoid** promising speed from DDL alone.

</details>

### Q116 · Advanced · What if the planner chooses a sequential scan?

<details><summary>Answer and follow-up</summary>

**Short answer** — Small or low-selectivity inputs can favor it. Compare estimates and actual buffers on a fixture.

**Reasoning** — Match equality prefixes, ranges and sort order to the concrete query. A suitable access path can avoid scanning unrelated tenants.

**Read** [V11__phase11_performance_indexes.sql](../../src/main/resources/db/migration/V11__phase11_performance_indexes.sql). **Follow-up** — How would you demonstrate this in V11__phase11_performance_indexes.sql with a negative control?

**Avoid** promising speed from DDL alone.

</details>

### Q117 · Beginner · Can multiple reads disagree?

<details><summary>Answer and follow-up</summary>

**Short answer** — Read committed can use a fresh snapshot per statement.

**Reasoning** — An overview and a separate list may observe different commits. Use a consistent snapshot for one report if required and account for long snapshot costs.

**Read** [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java). **Follow-up** — When would you change isolation?

**Avoid** equating readOnly with repeatable read.

</details>

### Q118 · Advanced · When would you change isolation?

<details><summary>Answer and follow-up</summary>

**Short answer** — Use a consistent snapshot for one report if required and account for long snapshot costs.

**Reasoning** — Read committed can use a fresh snapshot per statement. An overview and a separate list may observe different commits.

**Read** [JdbcDashboardQueryAdapter](../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcDashboardQueryAdapter with a negative control?

**Avoid** equating readOnly with repeatable read.

</details>

### Q119 · Intermediate · Why cap Hikari connections?

<details><summary>Answer and follow-up</summary>

**Short answer** — Each active connection consumes database resources.

**Reasoning** — The base maximum defaults to 25 per pool and can be overridden. Four such pools could request 100 connections before administration and migrations.

**Read** [application.yml](../../src/main/resources/application.yml). **Follow-up** — What changes with four replicas?

**Avoid** interpreting pool maximum as throughput.

</details>

### Q120 · Advanced · What changes with four replicas?

<details><summary>Answer and follow-up</summary>

**Short answer** — Four such pools could request 100 connections before administration and migrations.

**Reasoning** — Each active connection consumes database resources. The base maximum defaults to 25 per pool and can be overridden.

**Read** [application.yml](../../src/main/resources/application.yml). **Follow-up** — How would you demonstrate this in application.yml with a negative control?

**Avoid** interpreting pool maximum as throughput.

</details>

### Q121 · Beginner · How would you look for N+1?

<details><summary>Answer and follow-up</summary>

**Short answer** — Count SQL statements as the number of incident rows increases.

**Reasoning** — Assignee mapping is a good place to inspect repeated identity lookups. Collect distinct IDs and use a bulk lookup, then map locally. Verify query count.

**Read** [IncidentSupportHelper](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentSupportHelper.java). **Follow-up** — How can you reduce repeated work?

**Avoid** assuming a map alone removes database calls.

</details>

### Q122 · Advanced · How can you reduce repeated work?

<details><summary>Answer and follow-up</summary>

**Short answer** — Collect distinct IDs and use a bulk lookup, then map locally. Verify query count.

**Reasoning** — Count SQL statements as the number of incident rows increases. Assignee mapping is a good place to inspect repeated identity lookups.

**Read** [IncidentSupportHelper](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentSupportHelper.java). **Follow-up** — How would you demonstrate this in IncidentSupportHelper with a negative control?

**Avoid** assuming a map alone removes database calls.

</details>

### Q123 · Intermediate · How do you extend the schema safely?

<details><summary>Answer and follow-up</summary>

**Short answer** — Add a new ordered Flyway version for new storage.

**Reasoning** — V9 creates vector support and retrieval tables needed by indexing. No. Preserve backward-compatible reads and rehearse a forward fix or isolated restore.

**Read** [V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql). **Follow-up** — Does reverting a JAR revert Flyway?

**Avoid** rewriting applied checksums.

</details>

### Q124 · Advanced · Does reverting a JAR revert Flyway?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Preserve backward-compatible reads and rehearse a forward fix or isolated restore.

**Reasoning** — Add a new ordered Flyway version for new storage. V9 creates vector support and retrieval tables needed by indexing.

**Read** [V9__init_rag_knowledge_base_schema.sql](../../src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql). **Follow-up** — How would you demonstrate this in V9__init_rag_knowledge_base_schema.sql with a negative control?

**Avoid** rewriting applied checksums.

</details>

## Kafka

### Q125 · Beginner · Why keep Kafka in a monolith?

<details><summary>Answer and follow-up</summary>

**Short answer** — Independent groups can consume a durable log at different speeds.

**Reasoning** — Detection and projection need different local effects for the same ingestion. For one low-volume consumer a job table reduces operations. Multiple replayable readers favor a broker.

**Read** [OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java). **Follow-up** — When would a database queue suffice?

**Avoid** assuming microservices are required.

</details>

### Q126 · Advanced · When would a database queue suffice?

<details><summary>Answer and follow-up</summary>

**Short answer** — For one low-volume consumer a job table reduces operations. Multiple replayable readers favor a broker.

**Reasoning** — Independent groups can consume a durable log at different speeds. Detection and projection need different local effects for the same ingestion.

**Read** [OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java). **Follow-up** — How would you demonstrate this in OutboxEnqueueService with a negative control?

**Avoid** assuming microservices are required.

</details>

### Q127 · Intermediate · What is the routing unit?

<details><summary>Answer and follow-up</summary>

**Short answer** — The service key is derived from project and service IDs.

**Reasoning** — The producer sends it with the serialized envelope. More partitions alone cannot split one hot key. Sharding changes ordering requirements.

**Read** [PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java). **Follow-up** — What if one service dominates?

**Avoid** promising uniform distribution.

</details>

### Q128 · Advanced · What if one service dominates?

<details><summary>Answer and follow-up</summary>

**Short answer** — More partitions alone cannot split one hot key. Sharding changes ordering requirements.

**Reasoning** — The service key is derived from project and service IDs. The producer sends it with the serialized envelope.

**Read** [PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java). **Follow-up** — How would you demonstrate this in PartitionKeyGenerator with a negative control?

**Avoid** promising uniform distribution.

</details>

### Q129 · Beginner · What does a partition represent?

<details><summary>Answer and follow-up</summary>

**Short answer** — It is one ordered broker log within a topic.

**Reasoning** — Configured partition count bounds useful group parallelism. At most three group members can own partitions of that topic simultaneously.

**Read** [MessagingTopicConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/topic/MessagingTopicConfig.java). **Follow-up** — How many active readers for three partitions and five consumers?

**Avoid** multiplying partitions by group members.

</details>

### Q130 · Advanced · How many active readers for three partitions and five consumers?

<details><summary>Answer and follow-up</summary>

**Short answer** — At most three group members can own partitions of that topic simultaneously.

**Reasoning** — It is one ordered broker log within a topic. Configured partition count bounds useful group parallelism.

**Read** [MessagingTopicConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/topic/MessagingTopicConfig.java). **Follow-up** — How would you demonstrate this in MessagingTopicConfig with a negative control?

**Avoid** multiplying partitions by group members.

</details>

### Q131 · Intermediate · Why acks all?

<details><summary>Answer and follow-up</summary>

**Short answer** — The producer waits for in-sync replication acknowledgment.

**Reasoning** — With replication factor one only the leader may hold data. Producer retry protection cannot deduplicate a separate application send after a crash.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — Does idempotent production prevent outbox replay?

**Avoid** claiming replicated durability on one broker.

</details>

### Q132 · Advanced · Does idempotent production prevent outbox replay?

<details><summary>Answer and follow-up</summary>

**Short answer** — Producer retry protection cannot deduplicate a separate application send after a crash.

**Reasoning** — The producer waits for in-sync replication acknowledgment. With replication factor one only the leader may hold data.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — How would you demonstrate this in MessagingKafkaConfig with a negative control?

**Avoid** claiming replicated durability on one broker.

</details>

### Q133 · Beginner · When is a log acknowledged?

<details><summary>Answer and follow-up</summary>

**Short answer** — Processing returns before acknowledgment in this listener.

**Reasoning** — A committed database effect can precede offset advancement. A new owner can read the record again. Receipt checks must tolerate it.

**Read** [KafkaDetectionLogConsumer](../../src/main/java/com/incidentiq/detection/infrastructure/kafka/consumer/KafkaDetectionLogConsumer.java). **Follow-up** — What if rebalancing happens between them?

**Avoid** committing offsets first.

</details>

### Q134 · Advanced · What if rebalancing happens between them?

<details><summary>Answer and follow-up</summary>

**Short answer** — A new owner can read the record again. Receipt checks must tolerate it.

**Reasoning** — Processing returns before acknowledgment in this listener. A committed database effect can precede offset advancement.

**Read** [KafkaDetectionLogConsumer](../../src/main/java/com/incidentiq/detection/infrastructure/kafka/consumer/KafkaDetectionLogConsumer.java). **Follow-up** — How would you demonstrate this in KafkaDetectionLogConsumer with a negative control?

**Avoid** committing offsets first.

</details>

### Q135 · Intermediate · What travels outside the payload?

<details><summary>Answer and follow-up</summary>

**Short answer** — An envelope carries event identity, version and scope.

**Reasoning** — The log consumer validates type and version before typed processing. Deploy tolerant readers or a versioned route before incompatible writers.

**Read** [EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java). **Follow-up** — How do you evolve a schema?

**Avoid** assuming Java compilation checks stored messages.

</details>

### Q136 · Advanced · How do you evolve a schema?

<details><summary>Answer and follow-up</summary>

**Short answer** — Deploy tolerant readers or a versioned route before incompatible writers.

**Reasoning** — An envelope carries event identity, version and scope. The log consumer validates type and version before typed processing.

**Read** [EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java). **Follow-up** — How would you demonstrate this in EventEnvelope with a negative control?

**Avoid** assuming Java compilation checks stored messages.

</details>

### Q137 · Beginner · Why have a projection consumer?

<details><summary>Answer and follow-up</summary>

**Short answer** — It creates a separate processed view of an event.

**Reasoning** — Its receipt identity must be independent from detection. That would let the first group suppress a different legitimate effect.

**Read** [EventProcessingService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java). **Follow-up** — Could one global receipt work?

**Avoid** deduplicating solely by payload.

</details>

### Q138 · Advanced · Could one global receipt work?

<details><summary>Answer and follow-up</summary>

**Short answer** — That would let the first group suppress a different legitimate effect.

**Reasoning** — It creates a separate processed view of an event. Its receipt identity must be independent from detection.

**Read** [EventProcessingService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java). **Follow-up** — How would you demonstrate this in EventProcessingService with a negative control?

**Avoid** deduplicating solely by payload.

</details>

### Q139 · Intermediate · What if PostgreSQL commits while Kafka is down?

<details><summary>Answer and follow-up</summary>

**Short answer** — Pending intent survives the request.

**Reasoning** — Retryable failures are rescheduled until the attempt limit. Exhausted rows require explicit recovery. Investigate before replay.

**Read** [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java). **Follow-up** — Does processing resume indefinitely?

**Avoid** promising unconditional eventual delivery.

</details>

### Q140 · Advanced · Does processing resume indefinitely?

<details><summary>Answer and follow-up</summary>

**Short answer** — Exhausted rows require explicit recovery. Investigate before replay.

**Reasoning** — Pending intent survives the request. Retryable failures are rescheduled until the attempt limit.

**Read** [OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java). **Follow-up** — How would you demonstrate this in OutboxPublishCoordinator with a negative control?

**Avoid** promising unconditional eventual delivery.

</details>

### Q141 · Beginner · Why might an incident event never reach Kafka?

<details><summary>Answer and follow-up</summary>

**Short answer** — The adapter has a narrower topic allowlist than configuration.

**Reasoning** — An incident-created topic fails before the send call with default names. No. Reconcile policy in code and test configured business topics.

**Read** [KafkaEventPublisherAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java). **Follow-up** — Will more broker capacity fix it?

**Avoid** diagnosing every failure as lag.

</details>

### Q142 · Advanced · Will more broker capacity fix it?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Reconcile policy in code and test configured business topics.

**Reasoning** — The adapter has a narrower topic allowlist than configuration. An incident-created topic fails before the send call with default names.

**Read** [KafkaEventPublisherAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java). **Follow-up** — How would you demonstrate this in KafkaEventPublisherAdapter with a negative control?

**Avoid** diagnosing every failure as lag.

</details>

### Q143 · Intermediate · What does the claim token protect?

<details><summary>Answer and follow-up</summary>

**Short answer** — A conditional update checks current ownership.

**Reasoning** — An old worker cannot mark a newly claimed row with its stale token. No. It protects database status only. A recipient may already have a copy.

**Read** [JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java). **Follow-up** — Can fencing undo an accepted publish?

**Avoid** equating ownership with remote cancellation.

</details>

### Q144 · Advanced · Can fencing undo an accepted publish?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. It protects database status only. A recipient may already have a copy.

**Reasoning** — A conditional update checks current ownership. An old worker cannot mark a newly claimed row with its stale token.

**Read** [JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcOutboxRepositoryAdapter with a negative control?

**Avoid** equating ownership with remote cancellation.

</details>

### Q145 · Beginner · When should operators replay?

<details><summary>Answer and follow-up</summary>

**Short answer** — After diagnosing and addressing the failed event cause.

**Reasoning** — Replay changes what consumers may see and must be authorized. Inspect identity, receipts, resulting domain rows and attempts rather than only API success.

**Read** [EventReplayService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java). **Follow-up** — What should you compare after replay?

**Avoid** blind mass replay.

</details>

### Q146 · Advanced · What should you compare after replay?

<details><summary>Answer and follow-up</summary>

**Short answer** — Inspect identity, receipts, resulting domain rows and attempts rather than only API success.

**Reasoning** — After diagnosing and addressing the failed event cause. Replay changes what consumers may see and must be authorized.

**Read** [EventReplayService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java). **Follow-up** — How would you demonstrate this in EventReplayService with a negative control?

**Avoid** blind mass replay.

</details>

### Q147 · Intermediate · Why use a dead-letter path?

<details><summary>Answer and follow-up</summary>

**Short answer** — Repeatedly bad records can obstruct healthy traffic.

**Reasoning** — The listener error handler distinguishes retry behavior and recovery. Inject an unsupported schema in an isolated topic and inspect destination, headers and committed offset.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — How do you verify dead-letter handling?

**Avoid** assuming a configured DLT proves routing.

</details>

### Q148 · Advanced · How do you verify dead-letter handling?

<details><summary>Answer and follow-up</summary>

**Short answer** — Inject an unsupported schema in an isolated topic and inspect destination, headers and committed offset.

**Reasoning** — Repeatedly bad records can obstruct healthy traffic. The listener error handler distinguishes retry behavior and recovery.

**Read** [MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java). **Follow-up** — How would you demonstrate this in MessagingKafkaConfig with a negative control?

**Avoid** assuming a configured DLT proves routing.

</details>

### Q149 · Beginner · What converts detection into response work?

<details><summary>Answer and follow-up</summary>

**Short answer** — An incident listener interprets the detected event.

**Reasoning** — Automatic creation validates service scope and checks the primary episode. Yes. Check episode-level uniqueness separately from transport receipts.

**Read** [KafkaIncidentDetectedConsumer](../../src/main/java/com/incidentiq/incident/infrastructure/kafka/consumer/KafkaIncidentDetectedConsumer.java). **Follow-up** — Can two distinct event IDs refer to one episode?

**Avoid** using only the receipt table.

</details>

### Q150 · Advanced · Can two distinct event IDs refer to one episode?

<details><summary>Answer and follow-up</summary>

**Short answer** — Yes. Check episode-level uniqueness separately from transport receipts.

**Reasoning** — An incident listener interprets the detected event. Automatic creation validates service scope and checks the primary episode.

**Read** [KafkaIncidentDetectedConsumer](../../src/main/java/com/incidentiq/incident/infrastructure/kafka/consumer/KafkaIncidentDetectedConsumer.java). **Follow-up** — How would you demonstrate this in KafkaIncidentDetectedConsumer with a negative control?

**Avoid** using only the receipt table.

</details>

### Q151 · Intermediate · Why listen to several lifecycle topics?

<details><summary>Answer and follow-up</summary>

**Short answer** — One routing path handles incident, analysis and knowledge outcomes.

**Reasoning** — Order across these topics is independent. Check domain sequence and current state before triggering irreversible work.

**Read** [KafkaNotificationConsumer](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java). **Follow-up** — How do you handle a delayed completion?

**Avoid** assuming timestamps establish causality.

</details>

### Q152 · Advanced · How do you handle a delayed completion?

<details><summary>Answer and follow-up</summary>

**Short answer** — Check domain sequence and current state before triggering irreversible work.

**Reasoning** — One routing path handles incident, analysis and knowledge outcomes. Order across these topics is independent.

**Read** [KafkaNotificationConsumer](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java). **Follow-up** — How would you demonstrate this in KafkaNotificationConsumer with a negative control?

**Avoid** assuming timestamps establish causality.

</details>

### Q153 · Beginner · Which updates matter to historical retrieval?

<details><summary>Answer and follow-up</summary>

**Short answer** — The listener selects resolution, reopening and merge events.

**Reasoning** — An old resolution can become misleading after reopening. Deliver transitions in varied order and inspect retrievable revisions under the same project.

**Read** [KafkaHistoricalIncidentConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java). **Follow-up** — How do you test history freshness?

**Avoid** equating event arrival with indexed knowledge.

</details>

### Q154 · Advanced · How do you test history freshness?

<details><summary>Answer and follow-up</summary>

**Short answer** — Deliver transitions in varied order and inspect retrievable revisions under the same project.

**Reasoning** — The listener selects resolution, reopening and merge events. An old resolution can become misleading after reopening.

**Read** [KafkaHistoricalIncidentConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java). **Follow-up** — How would you demonstrate this in KafkaHistoricalIncidentConsumer with a negative control?

**Avoid** equating event arrival with indexed knowledge.

</details>

## Redis

### Q155 · Intermediate · Why version cache keys?

<details><summary>Answer and follow-up</summary>

**Short answer** — A namespace separates incompatible serialized shapes.

**Reasoning** — Project identity and filter hashes distinguish views. Include actor scope for personalized output or exclude it from shared cache entries.

**Read** [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java). **Follow-up** — What if two users have different inbox counts?

**Avoid** assuming one project implies identical views.

</details>

### Q156 · Advanced · What if two users have different inbox counts?

<details><summary>Answer and follow-up</summary>

**Short answer** — Include actor scope for personalized output or exclude it from shared cache entries.

**Reasoning** — A namespace separates incompatible serialized shapes. Project identity and filter hashes distinguish views.

**Read** [CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java). **Follow-up** — How would you demonstrate this in CacheKeyBuilder with a negative control?

**Avoid** assuming one project implies identical views.

</details>

### Q157 · Beginner · What if a cache read fails?

<details><summary>Answer and follow-up</summary>

**Short answer** — The adapter can return an empty result and load from source.

**Reasoning** — The database remains authoritative for these reads. Concurrent misses can overload PostgreSQL. Bound admission and watch connection waits.

**Read** [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java). **Follow-up** — Could graceful degradation still cause an outage?

**Avoid** assuming fallback is free.

</details>

### Q158 · Advanced · Could graceful degradation still cause an outage?

<details><summary>Answer and follow-up</summary>

**Short answer** — Concurrent misses can overload PostgreSQL. Bound admission and watch connection waits.

**Reasoning** — The adapter can return an empty result and load from source. The database remains authoritative for these reads.

**Read** [RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java). **Follow-up** — How would you demonstrate this in RedisCacheAsideAdapter with a negative control?

**Avoid** assuming fallback is free.

</details>

### Q159 · Intermediate · Why evict after commit?

<details><summary>Answer and follow-up</summary>

**Short answer** — A precommit miss could refill from old committed data.

**Reasoning** — A transaction callback delays invalidation until success. Stale values can live through TTL. Recheck membership independently and monitor errors.

**Read** [PostCommitCacheInvalidation](../../src/main/java/com/incidentiq/reliability/application/support/PostCommitCacheInvalidation.java). **Follow-up** — What if eviction fails?

**Avoid** claiming atomic cache and database changes.

</details>

### Q160 · Advanced · What if eviction fails?

<details><summary>Answer and follow-up</summary>

**Short answer** — Stale values can live through TTL. Recheck membership independently and monitor errors.

**Reasoning** — A precommit miss could refill from old committed data. A transaction callback delays invalidation until success.

**Read** [PostCommitCacheInvalidation](../../src/main/java/com/incidentiq/reliability/application/support/PostCommitCacheInvalidation.java). **Follow-up** — How would you demonstrate this in PostCommitCacheInvalidation with a negative control?

**Avoid** claiming atomic cache and database changes.

</details>

### Q161 · Beginner · How do replicas share a budget?

<details><summary>Answer and follow-up</summary>

**Short answer** — A Lua operation reads and updates a Redis hash atomically.

**Reasoning** — One key holds tokens and last refill time with expiration. Two requests can spend the same observed balance without serialization.

**Read** [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java). **Follow-up** — Why avoid separate get and set?

**Avoid** assuming a Java monitor spans machines.

</details>

### Q162 · Advanced · Why avoid separate get and set?

<details><summary>Answer and follow-up</summary>

**Short answer** — Two requests can spend the same observed balance without serialization.

**Reasoning** — A Lua operation reads and updates a Redis hash atomically. One key holds tokens and last refill time with expiration.

**Read** [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java). **Follow-up** — How would you demonstrate this in RedisTokenBucketRateLimiter with a negative control?

**Avoid** assuming a Java monitor spans machines.

</details>

### Q163 · Intermediate · Why distinguish 429 from 503?

<details><summary>Answer and follow-up</summary>

**Short answer** — Ordinary quota exhaustion differs from a failed closed backend.

**Reasoning** — The filter maps the decision source to a response. Respect retry guidance and add jitter. Avoid immediate retries while admission is degraded.

**Read** [ApiRateLimitAndBackpressureFilter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/ApiRateLimitAndBackpressureFilter.java). **Follow-up** — How should clients retry?

**Avoid** treating both responses as login errors.

</details>

### Q164 · Advanced · How should clients retry?

<details><summary>Answer and follow-up</summary>

**Short answer** — Respect retry guidance and add jitter. Avoid immediate retries while admission is degraded.

**Reasoning** — Ordinary quota exhaustion differs from a failed closed backend. The filter maps the decision source to a response.

**Read** [ApiRateLimitAndBackpressureFilter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/ApiRateLimitAndBackpressureFilter.java). **Follow-up** — How would you demonstrate this in ApiRateLimitAndBackpressureFilter with a negative control?

**Avoid** treating both responses as login errors.

</details>

### Q165 · Beginner · Why compare ownership before unlock?

<details><summary>Answer and follow-up</summary>

**Short answer** — A lease can expire and another client can acquire the key.

**Reasoning** — A conditional Lua delete protects a successor. No. Each protected store must enforce ownership or version itself.

**Read** [RedisDistributedLockAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/lock/RedisDistributedLockAdapter.java). **Follow-up** — Does that fence old database writes?

**Avoid** unconditionally deleting a lock.

</details>

### Q166 · Advanced · Does that fence old database writes?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Each protected store must enforce ownership or version itself.

**Reasoning** — A lease can expire and another client can acquire the key. A conditional Lua delete protects a successor.

**Read** [RedisDistributedLockAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/lock/RedisDistributedLockAdapter.java). **Follow-up** — How would you demonstrate this in RedisDistributedLockAdapter with a negative control?

**Avoid** unconditionally deleting a lock.

</details>

### Q167 · Intermediate · Can cached metadata grant membership?

<details><summary>Answer and follow-up</summary>

**Short answer** — Access is checked before returning project data.

**Reasoning** — Caching reduces metadata reads while authorization still requires scope. Repeated misses for nonexistent IDs still reach the source. Bound requests and avoid sharing denial details.

**Read** [ProjectLifecycleService](../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java). **Follow-up** — What is cache penetration here?

**Avoid** caching permissions under a metadata key.

</details>

### Q168 · Advanced · What is cache penetration here?

<details><summary>Answer and follow-up</summary>

**Short answer** — Repeated misses for nonexistent IDs still reach the source. Bound requests and avoid sharing denial details.

**Reasoning** — Access is checked before returning project data. Caching reduces metadata reads while authorization still requires scope.

**Read** [ProjectLifecycleService](../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java). **Follow-up** — How would you demonstrate this in ProjectLifecycleService with a negative control?

**Avoid** caching permissions under a metadata key.

</details>

### Q169 · Beginner · Is the subscriber registry Redis Pub/Sub?

<details><summary>Answer and follow-up</summary>

**Short answer** — It is a process-local concurrent map.

**Reasoning** — A subscriber resides on one application instance. Add cross-instance distribution and reload durable inbox state after reconnect. Pub/Sub alone has no replay.

**Read** [SseNotificationBrokerAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseNotificationBrokerAdapter.java). **Follow-up** — How would you scale stream fan-out?

**Avoid** claiming a shared subscriber registry.

</details>

### Q170 · Advanced · How would you scale stream fan-out?

<details><summary>Answer and follow-up</summary>

**Short answer** — Add cross-instance distribution and reload durable inbox state after reconnect. Pub/Sub alone has no replay.

**Reasoning** — It is a process-local concurrent map. A subscriber resides on one application instance.

**Read** [SseNotificationBrokerAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseNotificationBrokerAdapter.java). **Follow-up** — How would you demonstrate this in SseNotificationBrokerAdapter with a negative control?

**Avoid** claiming a shared subscriber registry.

</details>

## Algorithms

### Q171 · Intermediate · Which endpoint is excluded?

<details><summary>Answer and follow-up</summary>

**Short answer** — The predicate is start exclusive and end inclusive.

**Reasoning** — A 60-second window ending at 100 accepts 41 and 100 but excludes 40. Late arrivals disrupt FIFO assumptions. Tree insertion costs logarithmic time in distinct timestamps plus bucket append.

**Read** [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java). **Follow-up** — Why maintain a time tree?

**Avoid** calling every window operation constant time.

</details>

### Q172 · Advanced · Why maintain a time tree?

<details><summary>Answer and follow-up</summary>

**Short answer** — Late arrivals disrupt FIFO assumptions. Tree insertion costs logarithmic time in distinct timestamps plus bucket append.

**Reasoning** — The predicate is start exclusive and end inclusive. A 60-second window ending at 100 accepts 41 and 100 but excludes 40.

**Read** [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java). **Follow-up** — How would you demonstrate this in SlidingWindowAggregator with a negative control?

**Avoid** calling every window operation constant time.

</details>

### Q173 · Beginner · How are similar errors grouped?

<details><summary>Answer and follow-up</summary>

**Short answer** — Normalize unstable message fragments before hashing a scoped canonical string.

**Reasoning** — Request numbers can differ while exception and frame stay equal. Over-grouping is possible. Version changes and test positive and negative pairs.

**Read** [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java). **Follow-up** — What if normalization removes meaningful codes?

**Avoid** treating a fingerprint as a unique event ID.

</details>

### Q174 · Advanced · What if normalization removes meaningful codes?

<details><summary>Answer and follow-up</summary>

**Short answer** — Over-grouping is possible. Version changes and test positive and negative pairs.

**Reasoning** — Normalize unstable message fragments before hashing a scoped canonical string. Request numbers can differ while exception and frame stay equal.

**Read** [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java). **Follow-up** — How would you demonstrate this in ErrorFingerprintGenerator with a negative control?

**Avoid** treating a fingerprint as a unique event ID.

</details>

### Q175 · Intermediate · Why gate on sample size?

<details><summary>Answer and follow-up</summary>

**Short answer** — One failure in one request is a noisy 100 percent.

**Reasoning** — A minimum population precedes the percentage decision. 15 percent exceeds it provided the sample gate passes. Keep the denominator tied to eligible traffic.

**Read** [ErrorRateStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/ErrorRateStrategy.java). **Follow-up** — How do 3 failures in 20 compare to 10 percent?

**Avoid** counting every log line as a request.

</details>

### Q176 · Advanced · How do 3 failures in 20 compare to 10 percent?

<details><summary>Answer and follow-up</summary>

**Short answer** — 15 percent exceeds it provided the sample gate passes. Keep the denominator tied to eligible traffic.

**Reasoning** — One failure in one request is a noisy 100 percent. A minimum population precedes the percentage decision.

**Read** [ErrorRateStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/ErrorRateStrategy.java). **Follow-up** — How would you demonstrate this in ErrorRateStrategy with a negative control?

**Avoid** counting every log line as a request.

</details>

### Q177 · Beginner · How does jitter reduce retry waves?

<details><summary>Answer and follow-up</summary>

**Short answer** — A bounded factor spreads exponential delays.

**Reasoning** — The exponent is capped and the final delay is clamped. 400 ms with a sufficiently high ceiling. A lower cap changes the result.

**Read** [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java). **Follow-up** — What is attempt three at 100 ms base and midpoint jitter?

**Avoid** forgetting attempt one uses exponent zero.

</details>

### Q178 · Advanced · What is attempt three at 100 ms base and midpoint jitter?

<details><summary>Answer and follow-up</summary>

**Short answer** — 400 ms with a sufficiently high ceiling. A lower cap changes the result.

**Reasoning** — A bounded factor spreads exponential delays. The exponent is capped and the final delay is clamped.

**Read** [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java). **Follow-up** — How would you demonstrate this in BackoffCalculator with a negative control?

**Avoid** forgetting attempt one uses exponent zero.

</details>

### Q179 · Intermediate · Why combine ranks rather than scores?

<details><summary>Answer and follow-up</summary>

**Short answer** — Ranks avoid directly adding incomparable text and vector scores.

**Reasoning** — Chunk contributions accumulate across both ranked lists. Best rank then chunk ID provides stable ties. Sorting distinct candidates dominates time.

**Read** [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java). **Follow-up** — What resolves equal fused scores?

**Avoid** using zero-based ranks.

</details>

### Q180 · Advanced · What resolves equal fused scores?

<details><summary>Answer and follow-up</summary>

**Short answer** — Best rank then chunk ID provides stable ties. Sorting distinct candidates dominates time.

**Reasoning** — Ranks avoid directly adding incomparable text and vector scores. Chunk contributions accumulate across both ranked lists.

**Read** [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java). **Follow-up** — How would you demonstrate this in ReciprocalRankFusion with a negative control?

**Avoid** using zero-based ranks.

</details>

### Q181 · Beginner · Why overlap chunks?

<details><summary>Answer and follow-up</summary>

**Short answer** — Boundary text can carry the context needed by the next passage.

**Reasoning** — The target uses a character estimate and overlap is bounded. Progress could stop in a naive splitter. This implementation caps overlap at half the target.

**Read** [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java). **Follow-up** — What if overlap equals chunk length?

**Avoid** assuming character counts are exact tokens.

</details>

### Q182 · Advanced · What if overlap equals chunk length?

<details><summary>Answer and follow-up</summary>

**Short answer** — Progress could stop in a naive splitter. This implementation caps overlap at half the target.

**Reasoning** — Boundary text can carry the context needed by the next passage. The target uses a character estimate and overlap is bounded.

**Read** [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java). **Follow-up** — How would you demonstrate this in HeadingAwareChunker with a negative control?

**Avoid** assuming character counts are exact tokens.

</details>

### Q183 · Intermediate · How do you avoid one long manual dominating results?

<details><summary>Answer and follow-up</summary>

**Short answer** — Per-document caps diversify the sorted candidates.

**Reasoning** — Scope hints and verification state adjust scores before selection. With no other boosts the stale multiplier yields 0.8. Another candidate can outrank it.

**Read** [ContextReranker](../../src/main/java/com/incidentiq/rag/application/ranking/ContextReranker.java). **Follow-up** — What happens to a stale result scored 1?

**Avoid** calling a heuristic score a probability.

</details>

### Q184 · Advanced · What happens to a stale result scored 1?

<details><summary>Answer and follow-up</summary>

**Short answer** — With no other boosts the stale multiplier yields 0.8. Another candidate can outrank it.

**Reasoning** — Per-document caps diversify the sorted candidates. Scope hints and verification state adjust scores before selection.

**Read** [ContextReranker](../../src/main/java/com/incidentiq/rag/application/ranking/ContextReranker.java). **Follow-up** — How would you demonstrate this in ContextReranker with a negative control?

**Avoid** calling a heuristic score a probability.

</details>

### Q185 · Beginner · What must survive a cursor round trip?

<details><summary>Answer and follow-up</summary>

**Short answer** — The event time and identifier.

**Reasoning** — URL-safe encoding makes the tuple transportable. No. Validate structure and reapply project filters. Base64 carries no authorization.

**Read** [LogCursorCodec](../../src/main/java/com/incidentiq/ingestion/application/pipeline/LogCursorCodec.java). **Follow-up** — Is a decodable cursor trusted?

**Avoid** confusing encoding with signing.

</details>

### Q186 · Advanced · Is a decodable cursor trusted?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Validate structure and reapply project filters. Base64 carries no authorization.

**Reasoning** — The event time and identifier. URL-safe encoding makes the tuple transportable.

**Read** [LogCursorCodec](../../src/main/java/com/incidentiq/ingestion/application/pipeline/LogCursorCodec.java). **Follow-up** — How would you demonstrate this in LogCursorCodec with a negative control?

**Avoid** confusing encoding with signing.

</details>

## AI and retrieval

### Q187 · Intermediate · Why schedule investigation?

<details><summary>Answer and follow-up</summary>

**Short answer** — A durable job decouples user response from provider latency.

**Reasoning** — A worker can claim and record attempts separately. Inspect the completed attempt and validated analysis. Admission alone proves neither.

**Read** [InvestigationSchedulingService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationSchedulingService.java). **Follow-up** — Can an accepted request prove model success?

**Avoid** showing a queued job as a diagnosis.

</details>

### Q188 · Advanced · Can an accepted request prove model success?

<details><summary>Answer and follow-up</summary>

**Short answer** — Inspect the completed attempt and validated analysis. Admission alone proves neither.

**Reasoning** — A durable job decouples user response from provider latency. A worker can claim and record attempts separately.

**Read** [InvestigationSchedulingService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationSchedulingService.java). **Follow-up** — How would you demonstrate this in InvestigationSchedulingService with a negative control?

**Avoid** showing a queued job as a diagnosis.

</details>

### Q189 · Beginner · Why split a model call from the claim transaction?

<details><summary>Answer and follow-up</summary>

**Short answer** — Provider latency should not occupy a database connection.

**Reasoning** — TransactionTemplate bounds the claim and attempt creation. An old result must pass ownership checks. Inspect affected rows and test a successor claim.

**Read** [InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java). **Follow-up** — What if the lease expires during inference?

**Avoid** assuming a timeout stops model billing.

</details>

### Q190 · Advanced · What if the lease expires during inference?

<details><summary>Answer and follow-up</summary>

**Short answer** — An old result must pass ownership checks. Inspect affected rows and test a successor claim.

**Reasoning** — Provider latency should not occupy a database connection. TransactionTemplate bounds the claim and attempt creation.

**Read** [InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java). **Follow-up** — How would you demonstrate this in InvestigationExecutionService with a negative control?

**Avoid** assuming a timeout stops model billing.

</details>

### Q191 · Intermediate · How is an investigation grounded?

<details><summary>Answer and follow-up</summary>

**Short answer** — The builder gathers scoped incident facts and evidence.

**Reasoning** — Deadlines limit extra trace and historical context. It establishes an observation. Test alternative explanations against independent evidence.

**Read** [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java). **Follow-up** — Does an attached log establish causation?

**Avoid** equating co-occurrence with cause.

</details>

### Q192 · Advanced · Does an attached log establish causation?

<details><summary>Answer and follow-up</summary>

**Short answer** — It establishes an observation. Test alternative explanations against independent evidence.

**Reasoning** — The builder gathers scoped incident facts and evidence. Deadlines limit extra trace and historical context.

**Read** [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java). **Follow-up** — How would you demonstrate this in IncidentContextBuilder with a negative control?

**Avoid** equating co-occurrence with cause.

</details>

### Q193 · Beginner · What is a context budget?

<details><summary>Answer and follow-up</summary>

**Short answer** — A finite input and output allowance for a model request.

**Reasoning** — Approximate characters per token and overhead reserve space before pruning. Yes. Tokenization varies and minimum retained sections can keep the estimate high.

**Read** [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java). **Follow-up** — Can the estimate still overflow?

**Avoid** promising exact tokenizer behavior.

</details>

### Q194 · Advanced · Can the estimate still overflow?

<details><summary>Answer and follow-up</summary>

**Short answer** — Yes. Tokenization varies and minimum retained sections can keep the estimate high.

**Reasoning** — A finite input and output allowance for a model request. Approximate characters per token and overhead reserve space before pruning.

**Read** [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java). **Follow-up** — How would you demonstrate this in TokenBudgetManager with a negative control?

**Avoid** promising exact tokenizer behavior.

</details>

### Q195 · Intermediate · What does Spring AI contribute?

<details><summary>Answer and follow-up</summary>

**Short answer** — ChatClient and model options wrap provider calls.

**Reasoning** — The adapter sets a schema, completion budget and optional callbacks. Still parse, validate citations and assess semantics independently.

**Read** [OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java). **Follow-up** — Is structured generation sufficient?

**Avoid** trusting valid JSON.

</details>

### Q196 · Advanced · Is structured generation sufficient?

<details><summary>Answer and follow-up</summary>

**Short answer** — Still parse, validate citations and assess semantics independently.

**Reasoning** — ChatClient and model options wrap provider calls. The adapter sets a schema, completion budget and optional callbacks.

**Read** [OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java). **Follow-up** — How would you demonstrate this in OpenAiProviderAdapter with a negative control?

**Avoid** trusting valid JSON.

</details>

### Q197 · Beginner · Why provide an alternative model adapter?

<details><summary>Answer and follow-up</summary>

**Short answer** — The caller can target a different provider through the same boundary.

**Reasoning** — Local hosting can move inference costs and capacity onto the operator. Compare schema adherence, context behavior and latency using the same fixtures.

**Read** [OllamaProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/ollama/OllamaProviderAdapter.java). **Follow-up** — Can you swap models without evaluation?

**Avoid** calling local inference free.

</details>

### Q198 · Advanced · Can you swap models without evaluation?

<details><summary>Answer and follow-up</summary>

**Short answer** — Compare schema adherence, context behavior and latency using the same fixtures.

**Reasoning** — The caller can target a different provider through the same boundary. Local hosting can move inference costs and capacity onto the operator.

**Read** [OllamaProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/ollama/OllamaProviderAdapter.java). **Follow-up** — How would you demonstrate this in OllamaProviderAdapter with a negative control?

**Avoid** calling local inference free.

</details>

### Q199 · Intermediate · Can the model automatically fix production?

<details><summary>Answer and follow-up</summary>

**Short answer** — The exposed tools are scoped investigation callbacks.

**Reasoning** — The session supplies project and incident scope and counts calls. Treat logs as data and enforce capability limits outside the prompt. No repair action follows from model text.

**Read** [IncidentInvestigationTools](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/tool/IncidentInvestigationTools.java). **Follow-up** — What if untrusted logs request extra tools?

**Avoid** relying only on instructions.

</details>

### Q200 · Advanced · What if untrusted logs request extra tools?

<details><summary>Answer and follow-up</summary>

**Short answer** — Treat logs as data and enforce capability limits outside the prompt. No repair action follows from model text.

**Reasoning** — The exposed tools are scoped investigation callbacks. The session supplies project and incident scope and counts calls.

**Read** [IncidentInvestigationTools](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/tool/IncidentInvestigationTools.java). **Follow-up** — How would you demonstrate this in IncidentInvestigationTools with a negative control?

**Avoid** relying only on instructions.

</details>

### Q201 · Beginner · What prevents invented references?

<details><summary>Answer and follow-up</summary>

**Short answer** — The validator compares output with registered evidence and knowledge IDs.

**Reasoning** — It also rejects empty, oversized and malformed responses. Yes. Existence is weaker than entailment. Review the cited text against the claim.

**Read** [AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java). **Follow-up** — Can a correct ID support a false claim?

**Avoid** describing validation as hallucination elimination.

</details>

### Q202 · Advanced · Can a correct ID support a false claim?

<details><summary>Answer and follow-up</summary>

**Short answer** — Yes. Existence is weaker than entailment. Review the cited text against the claim.

**Reasoning** — The validator compares output with registered evidence and knowledge IDs. It also rejects empty, oversized and malformed responses.

**Read** [AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java). **Follow-up** — How would you demonstrate this in AiResponseValidator with a negative control?

**Avoid** describing validation as hallucination elimination.

</details>

### Q203 · Intermediate · What happens before embedding?

<details><summary>Answer and follow-up</summary>

**Short answer** — The parser inspects bounded bytes and extracts sanitized content.

**Reasoning** — It checks signatures and archive entries beyond the filename. No. Retrieved text can still contain misleading instructions. Preserve data boundaries.

**Read** [SafeDocumentParserAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/document/parser/SafeDocumentParserAdapter.java). **Follow-up** — Does clean text imply trusted instructions?

**Avoid** trusting the extension.

</details>

### Q204 · Advanced · Does clean text imply trusted instructions?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Retrieved text can still contain misleading instructions. Preserve data boundaries.

**Reasoning** — The parser inspects bounded bytes and extracts sanitized content. It checks signatures and archive entries beyond the filename.

**Read** [SafeDocumentParserAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/document/parser/SafeDocumentParserAdapter.java). **Follow-up** — How would you demonstrate this in SafeDocumentParserAdapter with a negative control?

**Avoid** trusting the extension.

</details>

### Q205 · Beginner · What makes a document searchable?

<details><summary>Answer and follow-up</summary>

**Short answer** — Indexing transforms a particular revision into searchable chunks and embeddings.

**Reasoning** — Durable work separates this from upload acceptance. Check job recovery, revision visibility and duplicate chunks on retry before serving results.

**Read** [IndexingExecutionService](../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java). **Follow-up** — What if the embedding provider fails halfway?

**Avoid** assuming ingestion guarantees retrieval.

</details>

### Q206 · Advanced · What if the embedding provider fails halfway?

<details><summary>Answer and follow-up</summary>

**Short answer** — Check job recovery, revision visibility and duplicate chunks on retry before serving results.

**Reasoning** — Indexing transforms a particular revision into searchable chunks and embeddings. Durable work separates this from upload acceptance.

**Read** [IndexingExecutionService](../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java). **Follow-up** — How would you demonstrate this in IndexingExecutionService with a negative control?

**Avoid** assuming ingestion guarantees retrieval.

</details>

### Q207 · Intermediate · Why pgvector here?

<details><summary>Answer and follow-up</summary>

**Short answer** — SQL can combine scoped metadata and vector distance in one database.

**Reasoning** — Cosine distance orders embeddings while relational predicates constrain candidates. No matching HNSW index in the migrations. Benchmark exact scans before considering approximate recall trade-offs.

**Read** [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java). **Follow-up** — Does V9 implement HNSW?

**Avoid** claiming an approximate index by default.

</details>

### Q208 · Advanced · Does V9 implement HNSW?

<details><summary>Answer and follow-up</summary>

**Short answer** — No matching HNSW index in the migrations. Benchmark exact scans before considering approximate recall trade-offs.

**Reasoning** — SQL can combine scoped metadata and vector distance in one database. Cosine distance orders embeddings while relational predicates constrain candidates.

**Read** [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java). **Follow-up** — How would you demonstrate this in JdbcKnowledgeRepositoryAdapter with a negative control?

**Avoid** claiming an approximate index by default.

</details>

### Q209 · Beginner · How is search scoped?

<details><summary>Answer and follow-up</summary>

**Short answer** — The public search requires VIEW_KNOWLEDGE and passes the project into retrieval.

**Reasoning** — Top K is bounded for explicit requests and filters narrow results. Seed identical passages in two projects. Assert returned IDs and citations in every strategy.

**Read** [KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java). **Follow-up** — How do you prove isolation?

**Avoid** filtering only in React.

</details>

### Q210 · Advanced · How do you prove isolation?

<details><summary>Answer and follow-up</summary>

**Short answer** — Seed identical passages in two projects. Assert returned IDs and citations in every strategy.

**Reasoning** — The public search requires VIEW_KNOWLEDGE and passes the project into retrieval. Top K is bounded for explicit requests and filters narrow results.

**Read** [KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java). **Follow-up** — How would you demonstrate this in KnowledgeRetrievalService with a negative control?

**Avoid** filtering only in React.

</details>

### Q211 · Intermediate · How would you assess retrieval quality?

<details><summary>Answer and follow-up</summary>

**Short answer** — Compare retrieved document IDs against labeled expected evidence.

**Reasoning** — Measure retrieval separately from the generated answer using fixed queries. They expose irrelevant context and let you test abstention. Follow with human citation review.

**Read** [RagEvaluationCalculator](../../src/main/java/com/incidentiq/rag/application/evaluation/RagEvaluationCalculator.java). **Follow-up** — Why include queries with no relevant document?

**Avoid** using model confidence as ground truth.

</details>

### Q212 · Advanced · Why include queries with no relevant document?

<details><summary>Answer and follow-up</summary>

**Short answer** — They expose irrelevant context and let you test abstention. Follow with human citation review.

**Reasoning** — Compare retrieved document IDs against labeled expected evidence. Measure retrieval separately from the generated answer using fixed queries.

**Read** [RagEvaluationCalculator](../../src/main/java/com/incidentiq/rag/application/evaluation/RagEvaluationCalculator.java). **Follow-up** — How would you demonstrate this in RagEvaluationCalculator with a negative control?

**Avoid** using model confidence as ground truth.

</details>

## Operations

### Q213 · Beginner · How does a dependency recover?

<details><summary>Answer and follow-up</summary>

**Short answer** — A breaker permits limited probes after an open interval.

**Reasoning** — Successful probes can restore normal calls. Local breakers can synchronize load. Measure recovery and spread retries.

**Read** [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). **Follow-up** — What if every instance probes together?

**Avoid** equating open with healthy.

</details>

### Q214 · Advanced · What if every instance probes together?

<details><summary>Answer and follow-up</summary>

**Short answer** — Local breakers can synchronize load. Measure recovery and spread retries.

**Reasoning** — A breaker permits limited probes after an open interval. Successful probes can restore normal calls.

**Read** [CircuitBreakerState](../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java). **Follow-up** — How would you demonstrate this in CircuitBreakerState with a negative control?

**Avoid** equating open with healthy.

</details>

### Q215 · Intermediate · What protects a slow LLM caller?

<details><summary>Answer and follow-up</summary>

**Short answer** — A semaphore and fixed executor bound concurrent provider work.

**Reasoning** — A time limit constrains how long a caller waits. Blocked calls can occupy worker threads even after cancellation. Inspect actual completion and queue age.

**Read** [ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java). **Follow-up** — Where can starvation still appear?

**Avoid** assuming cancellation always interrupts I/O.

</details>

### Q216 · Advanced · Where can starvation still appear?

<details><summary>Answer and follow-up</summary>

**Short answer** — Blocked calls can occupy worker threads even after cancellation. Inspect actual completion and queue age.

**Reasoning** — A semaphore and fixed executor bound concurrent provider work. A time limit constrains how long a caller waits.

**Read** [ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java). **Follow-up** — How would you demonstrate this in ProviderResilienceGuard with a negative control?

**Avoid** assuming cancellation always interrupts I/O.

</details>

### Q217 · Beginner · Why shed traffic before total failure?

<details><summary>Answer and follow-up</summary>

**Short answer** — Pressure signals can trigger earlier admission limits.

**Reasoning** — Rejecting optional work preserves scarce resources. Use observed saturation and latency for each workload and test recovery below thresholds.

**Read** [BackpressureCoordinatorAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/backpressure/BackpressureCoordinatorAdapter.java). **Follow-up** — How would you choose thresholds?

**Avoid** inventing an SLO from defaults.

</details>

### Q218 · Advanced · How would you choose thresholds?

<details><summary>Answer and follow-up</summary>

**Short answer** — Use observed saturation and latency for each workload and test recovery below thresholds.

**Reasoning** — Pressure signals can trigger earlier admission limits. Rejecting optional work preserves scarce resources.

**Read** [BackpressureCoordinatorAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/backpressure/BackpressureCoordinatorAdapter.java). **Follow-up** — How would you demonstrate this in BackpressureCoordinatorAdapter with a negative control?

**Avoid** inventing an SLO from defaults.

</details>

### Q219 · Intermediate · How does delivery survive a worker crash?

<details><summary>Answer and follow-up</summary>

**Short answer** — Claims expire and recovery can release stuck work.

**Reasoning** — Attempts separate a destination from each execution. Retry can duplicate it. Use receiver idempotency where available and retain attempt evidence.

**Read** [NotificationDeliveryExecutionService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java). **Follow-up** — What if the remote side already sent mail?

**Avoid** promising exactly one visible notification.

</details>

### Q220 · Advanced · What if the remote side already sent mail?

<details><summary>Answer and follow-up</summary>

**Short answer** — Retry can duplicate it. Use receiver idempotency where available and retain attempt evidence.

**Reasoning** — Claims expire and recovery can release stuck work. Attempts separate a destination from each execution.

**Read** [NotificationDeliveryExecutionService](../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java). **Follow-up** — How would you demonstrate this in NotificationDeliveryExecutionService with a negative control?

**Avoid** promising exactly one visible notification.

</details>

### Q221 · Beginner · Why carry correlation IDs?

<details><summary>Answer and follow-up</summary>

**Short answer** — They connect application logs for one request.

**Reasoning** — A propagated identifier helps locate related asynchronous evidence. A trace groups spans and each span describes an operation. One correlation value cannot reconstruct timing.

**Read** [CorrelationIdFilter](../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java). **Follow-up** — Is that the same as a span ID?

**Avoid** using request IDs as metric labels.

</details>

### Q222 · Advanced · Is that the same as a span ID?

<details><summary>Answer and follow-up</summary>

**Short answer** — A trace groups spans and each span describes an operation. One correlation value cannot reconstruct timing.

**Reasoning** — They connect application logs for one request. A propagated identifier helps locate related asynchronous evidence.

**Read** [CorrelationIdFilter](../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java). **Follow-up** — How would you demonstrate this in CorrelationIdFilter with a negative control?

**Avoid** using request IDs as metric labels.

</details>

### Q223 · Intermediate · Why measure at the HTTP boundary?

<details><summary>Answer and follow-up</summary>

**Short answer** — The filter observes request outcomes across handlers.

**Reasoning** — It feeds indicators used in service-level reporting. Yes. A later Kafka failure needs a separate freshness or delivery indicator.

**Read** [HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java). **Follow-up** — Can a successful ingestion response hide a failure?

**Avoid** equating HTTP success with completed detection.

</details>

### Q224 · Advanced · Can a successful ingestion response hide a failure?

<details><summary>Answer and follow-up</summary>

**Short answer** — Yes. A later Kafka failure needs a separate freshness or delivery indicator.

**Reasoning** — The filter observes request outcomes across handlers. It feeds indicators used in service-level reporting.

**Read** [HttpSloMetricsFilter](../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java). **Follow-up** — How would you demonstrate this in HttpSloMetricsFilter with a negative control?

**Avoid** equating HTTP success with completed detection.

</details>

### Q225 · Beginner · What does an error budget express?

<details><summary>Answer and follow-up</summary>

**Short answer** — Allowed failure relative to a target and observation count.

**Reasoning** — Budget snapshots depend on the counted population. Ten failures consume the allowance. Count the same interval and exclusions across replicas.

**Read** [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java). **Follow-up** — For 10000 eligible requests at a hypothetical 99.9 percent target?

**Avoid** claiming the target was achieved.

</details>

### Q226 · Advanced · For 10000 eligible requests at a hypothetical 99.9 percent target?

<details><summary>Answer and follow-up</summary>

**Short answer** — Ten failures consume the allowance. Count the same interval and exclusions across replicas.

**Reasoning** — Allowed failure relative to a target and observation count. Budget snapshots depend on the counted population.

**Read** [SloErrorBudgetMetrics](../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java). **Follow-up** — How would you demonstrate this in SloErrorBudgetMetrics with a negative control?

**Avoid** claiming the target was achieved.

</details>

### Q227 · Intermediate · How do you separate lag from backlog?

<details><summary>Answer and follow-up</summary>

**Short answer** — Outbox pending work precedes the broker while lag follows publication.

**Reasoning** — Compare pending rows, send failures and consumer offsets. Inspect failed publications and input traffic. A consumer cannot lag on absent records.

**Read** [MicrometerMessagingMetricsAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/MicrometerMessagingMetricsAdapter.java). **Follow-up** — What if lag is zero with no new incidents?

**Avoid** watching only group lag.

</details>

### Q228 · Advanced · What if lag is zero with no new incidents?

<details><summary>Answer and follow-up</summary>

**Short answer** — Inspect failed publications and input traffic. A consumer cannot lag on absent records.

**Reasoning** — Outbox pending work precedes the broker while lag follows publication. Compare pending rows, send failures and consumer offsets.

**Read** [MicrometerMessagingMetricsAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/MicrometerMessagingMetricsAdapter.java). **Follow-up** — How would you demonstrate this in MicrometerMessagingMetricsAdapter with a negative control?

**Avoid** watching only group lag.

</details>

### Q229 · Beginner · How do you triage a latency alert?

<details><summary>Answer and follow-up</summary>

**Short answer** — Check rate, errors and histogram quantiles by bounded route.

**Reasoning** — Then compare Hikari saturation and provider timings. Quantiles are not additive. Aggregate compatible buckets before computing a percentile.

**Read** [incidentiq-alerts.yml](../../infra/prometheus/rules/incidentiq-alerts.yml). **Follow-up** — Why avoid averaging instance p99 values?

**Avoid** interpreting missing series as zero.

</details>

### Q230 · Advanced · Why avoid averaging instance p99 values?

<details><summary>Answer and follow-up</summary>

**Short answer** — Quantiles are not additive. Aggregate compatible buckets before computing a percentile.

**Reasoning** — Check rate, errors and histogram quantiles by bounded route. Then compare Hikari saturation and provider timings.

**Read** [incidentiq-alerts.yml](../../infra/prometheus/rules/incidentiq-alerts.yml). **Follow-up** — How would you demonstrate this in incidentiq-alerts.yml with a negative control?

**Avoid** interpreting missing series as zero.

</details>

### Q231 · Intermediate · How do you handle traffic spikes?

<details><summary>Answer and follow-up</summary>

**Short answer** — A bounded queue and caller participation slow submission.

**Reasoning** — The next polling cycle depends on completion and available work. Compare arrival and drain rates, inspect oldest age and apply admission limits before disk exhaustion.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — What if backlog keeps rising?

**Avoid** increasing worker count without checking the database.

</details>

### Q232 · Advanced · What if backlog keeps rising?

<details><summary>Answer and follow-up</summary>

**Short answer** — Compare arrival and drain rates, inspect oldest age and apply admission limits before disk exhaustion.

**Reasoning** — A bounded queue and caller participation slow submission. The next polling cycle depends on completion and available work.

**Read** [OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java). **Follow-up** — How would you demonstrate this in OutboxPublisherLifecycle with a negative control?

**Avoid** increasing worker count without checking the database.

</details>

## Delivery

### Q233 · Beginner · Why use two Java stages?

<details><summary>Answer and follow-up</summary>

**Short answer** — The JDK builds the JAR and a JRE runs it.

**Reasoning** — Runtime uses a dedicated user and copies a SNAPSHOT artifact. The packaging command skips tests. Require independent verification and review the artifact glob for version changes.

**Read** [Dockerfile](../../Dockerfile). **Follow-up** — Does the Docker build run release tests?

**Avoid** claiming image creation is a test gate.

</details>

### Q234 · Advanced · Does the Docker build run release tests?

<details><summary>Answer and follow-up</summary>

**Short answer** — The packaging command skips tests. Require independent verification and review the artifact glob for version changes.

**Reasoning** — The JDK builds the JAR and a JRE runs it. Runtime uses a dedicated user and copies a SNAPSHOT artifact.

**Read** [Dockerfile](../../Dockerfile). **Follow-up** — How would you demonstrate this in Dockerfile with a negative control?

**Avoid** claiming image creation is a test gate.

</details>

### Q235 · Intermediate · What runs the SPA in production?

<details><summary>Answer and follow-up</summary>

**Short answer** — Node builds static assets and Nginx serves the output.

**Reasoning** — npm ci uses the lockfile and the build script type-checks. A browser can inspect shipped assets. Keep provider credentials in backend runtime configuration.

**Read** [Dockerfile](../../frontend/Dockerfile). **Follow-up** — Can a bundled variable remain secret?

**Avoid** putting keys into Vite inputs.

</details>

### Q236 · Advanced · Can a bundled variable remain secret?

<details><summary>Answer and follow-up</summary>

**Short answer** — A browser can inspect shipped assets. Keep provider credentials in backend runtime configuration.

**Reasoning** — Node builds static assets and Nginx serves the output. npm ci uses the lockfile and the build script type-checks.

**Read** [Dockerfile](../../frontend/Dockerfile). **Follow-up** — How would you demonstrate this in Dockerfile with a negative control?

**Avoid** putting keys into Vite inputs.

</details>

### Q237 · Beginner · Where is the network edge?

<details><summary>Answer and follow-up</summary>

**Short answer** — The proxy publishes HTTP and HTTPS with loopback defaults.

**Reasoning** — Infrastructure services use container networking and named storage. No. Check bindings, certificates, firewall and actual public reachability.

**Read** [compose.prod.yml](../../compose.prod.yml). **Follow-up** — Does this imply a public deployment?

**Avoid** sharing a guessed URL.

</details>

### Q238 · Advanced · Does this imply a public deployment?

<details><summary>Answer and follow-up</summary>

**Short answer** — No. Check bindings, certificates, firewall and actual public reachability.

**Reasoning** — The proxy publishes HTTP and HTTPS with loopback defaults. Infrastructure services use container networking and named storage.

**Read** [compose.prod.yml](../../compose.prod.yml). **Follow-up** — How would you demonstrate this in compose.prod.yml with a negative control?

**Avoid** sharing a guessed URL.

</details>

### Q239 · Intermediate · Why disable proxy buffering?

<details><summary>Answer and follow-up</summary>

**Short answer** — SSE messages must reach clients incrementally.

**Reasoning** — Long read timeouts allow quiet intervals between heartbeat writes. An upstream intermediary may buffer or close idle connections. Measure arrival times through the full path.

**Read** [default.conf](../../infra/nginx/default.conf). **Follow-up** — What else can delay a stream?

**Avoid** checking only a 200 response.

</details>

### Q240 · Advanced · What else can delay a stream?

<details><summary>Answer and follow-up</summary>

**Short answer** — An upstream intermediary may buffer or close idle connections. Measure arrival times through the full path.

**Reasoning** — SSE messages must reach clients incrementally. Long read timeouts allow quiet intervals between heartbeat writes.

**Read** [default.conf](../../infra/nginx/default.conf). **Follow-up** — How would you demonstrate this in default.conf with a negative control?

**Avoid** checking only a 200 response.

</details>

### Q241 · Beginner · What separates compile from verification?

<details><summary>Answer and follow-up</summary>

**Short answer** — Maven verify runs later lifecycle checks beyond compilation.

**Reasoning** — Frontend testing and scanning are separate jobs. Here lint invokes TypeScript checking. Read package scripts before describing static checks.

**Read** [ci.yml](../../../.github/workflows/ci.yml). **Follow-up** — Does frontend lint imply ESLint coverage?

**Avoid** counting the same check twice.

</details>

### Q242 · Advanced · Does frontend lint imply ESLint coverage?

<details><summary>Answer and follow-up</summary>

**Short answer** — Here lint invokes TypeScript checking. Read package scripts before describing static checks.

**Reasoning** — Maven verify runs later lifecycle checks beyond compilation. Frontend testing and scanning are separate jobs.

**Read** [ci.yml](../../../.github/workflows/ci.yml). **Follow-up** — How would you demonstrate this in ci.yml with a negative control?

**Avoid** counting the same check twice.

</details>

### Q243 · Intermediate · Does the release job actually deploy?

<details><summary>Answer and follow-up</summary>

**Short answer** — The production step reports metadata and checks configuration.

**Reasoning** — Build and registry instructions exist separately from host rollout. The script can exit successfully without deploying. Require independent host evidence.

**Read** [release.yml](../../../.github/workflows/release.yml). **Follow-up** — What if the host secret is missing?

**Avoid** calling green CI a live release.

</details>

### Q244 · Advanced · What if the host secret is missing?

<details><summary>Answer and follow-up</summary>

**Short answer** — The script can exit successfully without deploying. Require independent host evidence.

**Reasoning** — The production step reports metadata and checks configuration. Build and registry instructions exist separately from host rollout.

**Read** [release.yml](../../../.github/workflows/release.yml). **Follow-up** — How would you demonstrate this in release.yml with a negative control?

**Avoid** calling green CI a live release.

</details>

### Q245 · Beginner · What is stronger than a dump checksum?

<details><summary>Answer and follow-up</summary>

**Short answer** — An isolated test restore exercises database reconstruction.

**Reasoning** — Listing the archive alone cannot prove rows can be read. Compare extension availability, embedding counts, dimensions and sample scoped retrieval after restore.

**Read** [verify-backup.sh](../../scripts/backup/verify-backup.sh). **Follow-up** — What would you verify for pgvector?

**Avoid** calling an archive listing disaster recovery.

</details>

### Q246 · Advanced · What would you verify for pgvector?

<details><summary>Answer and follow-up</summary>

**Short answer** — Compare extension availability, embedding counts, dimensions and sample scoped retrieval after restore.

**Reasoning** — An isolated test restore exercises database reconstruction. Listing the archive alone cannot prove rows can be read.

**Read** [verify-backup.sh](../../scripts/backup/verify-backup.sh). **Follow-up** — How would you demonstrate this in verify-backup.sh with a negative control?

**Avoid** calling an archive listing disaster recovery.

</details>

### Q247 · Intermediate · What does rollback replace?

<details><summary>Answer and follow-up</summary>

**Short answer** — The script targets application images and checks health and smoke behavior.

**Reasoning** — Persistent database schema remains at its migrated version. Stop rollout and coordinate a compatible forward fix or rehearsed recovery with explicit data-loss analysis.

**Read** [rollback.sh](../../scripts/deployment/rollback.sh). **Follow-up** — What if old code cannot read the schema?

**Avoid** automatically dropping volumes.

</details>

### Q248 · Advanced · What if old code cannot read the schema?

<details><summary>Answer and follow-up</summary>

**Short answer** — Stop rollout and coordinate a compatible forward fix or rehearsed recovery with explicit data-loss analysis.

**Reasoning** — The script targets application images and checks health and smoke behavior. Persistent database schema remains at its migrated version.

**Read** [rollback.sh](../../scripts/deployment/rollback.sh). **Follow-up** — How would you demonstrate this in rollback.sh with a negative control?

**Avoid** automatically dropping volumes.

</details>

## Testing

### Q249 · Beginner · Why test transitions without Spring?

<details><summary>Answer and follow-up</summary>

**Short answer** — Pure domain tests isolate legal moves and invariants.

**Reasoning** — A failed assertion localizes policy regressions quickly. Persistence races require two database transactions against a real schema.

**Read** [IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java). **Follow-up** — What does that miss?

**Avoid** claiming concurrency coverage from a sequential test.

</details>

### Q250 · Advanced · What does that miss?

<details><summary>Answer and follow-up</summary>

**Short answer** — Persistence races require two database transactions against a real schema.

**Reasoning** — Pure domain tests isolate legal moves and invariants. A failed assertion localizes policy regressions quickly.

**Read** [IncidentDomainAndStateMachineTest](../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java). **Follow-up** — How would you demonstrate this in IncidentDomainAndStateMachineTest with a negative control?

**Avoid** claiming concurrency coverage from a sequential test.

</details>

### Q251 · Intermediate · What does a web slice isolate?

<details><summary>Answer and follow-up</summary>

**Short answer** — Request mapping and security behavior with selected collaborators.

**Reasoning** — It can exercise missing or incorrect credentials cheaply. Use separately signed tokens and real membership data to test decoder and tenant isolation together.

**Read** [WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). **Follow-up** — When is a mocked principal insufficient?

**Avoid** equating mocked roles with key verification.

</details>

### Q252 · Advanced · When is a mocked principal insufficient?

<details><summary>Answer and follow-up</summary>

**Short answer** — Use separately signed tokens and real membership data to test decoder and tenant isolation together.

**Reasoning** — Request mapping and security behavior with selected collaborators. It can exercise missing or incorrect credentials cheaply.

**Read** [WebSecuritySliceTest](../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). **Follow-up** — How would you demonstrate this in WebSecuritySliceTest with a negative control?

**Avoid** equating mocked roles with key verification.

</details>

### Q253 · Beginner · What can ArchUnit enforce?

<details><summary>Answer and follow-up</summary>

**Short answer** — Compiled dependencies can be checked against structural rules.

**Reasoning** — A forbidden import can break a boundary even when behavior tests pass. SQL strings and event semantics can violate isolation without a forbidden dependency.

**Read** [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java). **Follow-up** — What cannot imports prove?

**Avoid** claiming architecture guarantees correctness.

</details>

### Q254 · Advanced · What cannot imports prove?

<details><summary>Answer and follow-up</summary>

**Short answer** — SQL strings and event semantics can violate isolation without a forbidden dependency.

**Reasoning** — Compiled dependencies can be checked against structural rules. A forbidden import can break a boundary even when behavior tests pass.

**Read** [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java). **Follow-up** — How would you demonstrate this in ArchitectureFitnessTest with a negative control?

**Avoid** claiming architecture guarantees correctness.

</details>

### Q255 · Intermediate · Why use Testcontainers for replay?

<details><summary>Answer and follow-up</summary>

**Short answer** — Real broker and database behavior matters to offset and receipt tests.

**Reasoning** — The flow covers publication, duplicates and recovery paths under test configuration. Check the sent event types. Add explicit incident-created routing through the real producer.

**Read** [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java). **Follow-up** — Does it exercise all business topics?

**Avoid** assuming one topic covers the allowlist.

</details>

### Q256 · Advanced · Does it exercise all business topics?

<details><summary>Answer and follow-up</summary>

**Short answer** — Check the sent event types. Add explicit incident-created routing through the real producer.

**Reasoning** — Real broker and database behavior matters to offset and receipt tests. The flow covers publication, duplicates and recovery paths under test configuration.

**Read** [KafkaMessagingIntegrationTest](../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java). **Follow-up** — How would you demonstrate this in KafkaMessagingIntegrationTest with a negative control?

**Avoid** assuming one topic covers the allowlist.

</details>

### Q257 · Beginner · Why separate Vitest from Playwright?

<details><summary>Answer and follow-up</summary>

**Short answer** — Component tests exercise UI behavior under controlled dependencies.

**Reasoning** — A browser test can additionally cover routing and transport. Open a real authenticated stream and assert incremental arrival before closing it.

**Read** [app.test.tsx](../../frontend/src/test/app.test.tsx). **Follow-up** — How would you detect proxy buffering?

**Avoid** using a mocked response as a live network test.

</details>

### Q258 · Advanced · How would you detect proxy buffering?

<details><summary>Answer and follow-up</summary>

**Short answer** — Open a real authenticated stream and assert incremental arrival before closing it.

**Reasoning** — Component tests exercise UI behavior under controlled dependencies. A browser test can additionally cover routing and transport.

**Read** [app.test.tsx](../../frontend/src/test/app.test.tsx). **Follow-up** — How would you demonstrate this in app.test.tsx with a negative control?

**Avoid** using a mocked response as a live network test.

</details>
