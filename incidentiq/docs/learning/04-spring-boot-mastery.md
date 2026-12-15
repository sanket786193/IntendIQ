# 04 spring boot mastery

[Contents](README.md) · [05 architecture mastery](05-architecture-mastery.md) →

## Startup in dependency order

1. [IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java) passes args to SpringApplication. Boot builds an environment from base settings, active profiles and overrides. Compare [application-prod.yml](../../src/main/resources/application-prod.yml) and [application-test.yml](../../src/test/resources/application-test.yml).
2. Component scanning registers annotated types and configuration classes. Conditional auto-configuration supplies infrastructure where explicit beans have not taken over. Property binding prepares objects such as MessagingProperties. Check enabled flags before looking for consumers.
3. The container resolves constructor dependencies, creates singletons, applies lifecycle callbacks and wraps advised methods. AOP here means a proxy can begin a transaction before entering a service and commit on return. Startup can fail on invalid keys, absent collaborators or unavailable database.
4. DataSource, Flyway migrations and persistence infrastructure prepare storage. Security chains and MVC mappings serve the embedded application. Lifecycle components and scheduled tasks start around context refresh. This is dependency order, not a measured total ordering of unrelated beans.
5. Check readiness and actual business dependencies separately. On shutdown stop admission and polling and let bounded work finish.

## Trace POST /api/v1/logs/ingest

[SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) selects order 1. [ServiceApiKeyAuthenticationFilter](../../src/main/java/com/incidentiq/security/filter/ServiceApiKeyAuthenticationFilter.java) delegates verification and installs the service identity in the security context. DispatcherServlet maps the body and principal to [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java).ingestSingle. IngestLogUseCase dispatches to [LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java).ingest. [LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java).create validates, normalizes and sanitizes. LogEventRepositoryPort.insertSingle reaches [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java) and PostgreSQL. A new record invokes the publisher port, [OutboxIngestionEventPublisherAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/messaging/OutboxIngestionEventPublisherAdapter.java) and OutboxEnqueueService in the write path. On service return the proxy commits before MVC serializes the response. New gives 201, duplicate success gives 200. A conflict or invalid input follows the exception path.



[LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java)

```java
@RequestMapping("/api/v1/logs/ingest")
@PostMapping
IngestLogResult result = ingestLogUseCase.ingest(new IngestLogCommand(
servicePrincipal.projectId(),
servicePrincipal.serviceId(),
servicePrincipal.environment(),
HttpStatus status = result.status() == IngestLogResult.Status.INGESTED
? HttpStatus.CREATED
: HttpStatus.OK;
@PostMapping("/batch")
servicePrincipal.projectId(),
servicePrincipal.serviceId(),
servicePrincipal.environment(),
```

### Where does bootstrapping begin?

[IncidentIqApplication](../../src/main/java/com/incidentiq/IncidentIqApplication.java) · SpringApplication.run creates the application context. The annotated root establishes component discovery beneath com.incidentiq.

**Try it** — What if an adapter moves outside that tree? Write a counterexample before reading the answer key.

### Why supply a clock bean?

[ClockConfig](../../src/main/java/com/incidentiq/config/ClockConfig.java) · The container owns a shared time dependency. Constructor injection makes fixed-time unit tests possible.

**Try it** — What if a use case calls Instant.now directly? Write a counterexample before reading the answer key.

### How are topic settings grouped?

[MessagingProperties](../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingProperties.java) · Configuration properties bind external values to typed settings. MessagingConfigAdapter exposes them behind an application boundary.

**Try it** — Does binding enable Kafka by itself? Write a counterexample before reading the answer key.

### Why check prod separately?

[ProductionConfigurationValidator](../../src/main/java/com/incidentiq/security/config/ProductionConfigurationValidator.java) · Deployment settings can be invalid despite successful binding. A startup guard can reject unsafe combinations before traffic.

**Try it** — Does a test-profile boot prove production readiness? Write a counterexample before reading the answer key.

### Where does auto-configuration end?

[MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java) · Explicit bean factories customize producer and listener behavior. KafkaProperties supplies a base which the configuration overrides.

**Try it** — Who wins for auto commit? Write a counterexample before reading the answer key.

### How does Spring choose single versus batch?

[LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java) · DispatcherServlet matches the method and mapped path. The class prefix combines with an optional batch suffix.

**Try it** — What if JSON cannot bind? Write a counterexample before reading the answer key.

### What centralizes error translation?

[GlobalExceptionHandler](../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java) · Controller advice maps MVC exceptions into HTTP responses. A shared ProblemDetail shape gives clients a consistent contract.

**Try it** — Will it handle all authentication failures? Write a counterexample before reading the answer key.

### Where is the atomic boundary?

[LogIngestionService](../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java) · A proxied transactional method wraps persistence and enqueue. Participating database writes can roll back together on a runtime failure.

**Try it** — What about self-invocation? Write a counterexample before reading the answer key.

### Why a separate transaction for last use?

[ServiceCredentialPersistenceAdapter](../../src/main/java/com/incidentiq/service/infrastructure/persistence/adapter/ServiceCredentialPersistenceAdapter.java) · REQUIRES_NEW suspends the verification transaction. The touch can write independently of a read-only outer scope.

**Try it** — What if every request needs a second connection? Write a counterexample before reading the answer key.

### How is polling stopped?

[OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java) · Lifecycle methods gate work and shut down the executor. The component waits a bounded time then requests forced shutdown.

**Try it** — Can shutdown guarantee every send finishes? Write a counterexample before reading the answer key.

### What makes indexing asynchronous?

[BoundedIndexingWorkerScheduler](../../src/main/java/com/incidentiq/rag/infrastructure/scheduler/BoundedIndexingWorkerScheduler.java) · Scheduled polling executes pending work outside the upload request. A fixed delay separates invocations on a scheduler.

**Try it** — Is this equivalent to durable @Async? Write a counterexample before reading the answer key.

### Which health group includes the database?

[application.yml](../../src/main/resources/application.yml) · Readiness includes readinessState and db in the base profile. Liveness checks process state separately.

**Try it** — Should a Kafka outage restart all pods or processes? Write a counterexample before reading the answer key.

### Why bind request DTOs?

[AuthController](../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java) · A transport contract isolates HTTP from commands. Bean validation and domain checks serve different stages.

**Try it** — Can validation prove project membership? Write a counterexample before reading the answer key.
