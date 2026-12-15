# 06 design patterns

[Contents](README.md) · [07 security mastery](07-security-mastery.md) →

### How does a registry differ from a strategy?

[DetectionStrategyRegistry](../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java) · A registry finds the implementation by rule type. The selected strategy evaluates the window without a central calculation switch.

**Try it** — Why keep a registry over a switch? Write a counterexample before reading the answer key.

### Why centralize creation in a factory?

[LogEventFactory](../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java) · One construction path can enforce validation and normalization. Both ingestion shapes need the same domain representation.

**Try it** — What would a plain constructor cost? Write a counterexample before reading the answer key.

### Where is a builder useful?

[OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java) · Named steps assemble provider options. The adapter can add optional tool callbacks before building the model.

**Try it** — Why avoid one huge constructor? Write a counterexample before reading the answer key.

### What is the repository boundary?

[UserPersistenceAdapter](../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java) · UserRepositoryPort describes domain operations. An adapter maps between persistence and domain representations.

**Try it** — Why not expose JPA everywhere? Write a counterexample before reading the answer key.

### Where is the observer style visible?

[DetectionEpisodeRecoveryEventListener](../../src/main/java/com/incidentiq/incident/infrastructure/messaging/DetectionEpisodeRecoveryEventListener.java) · An EventListener reacts to a recovery fact. Spring dispatch decouples the emitter from the incident use case.

**Try it** — Does this have Kafka durability? Write a counterexample before reading the answer key.

### Which chain handles raw input?

[LogValidationChain](../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationChain.java) · A list of rules applies successive checks. The default chain composes specialized validators in order.

**Try it** — Is this classic exclusive dispatch? Write a counterexample before reading the answer key.

### What makes the dashboard facade-like?

[DashboardAggregationService](../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java) · It presents use-case operations over project checks and queries. Clients receive a composed read view through a smaller surface.

**Try it** — When is a separate read store justified? Write a counterexample before reading the answer key.

### Why adapt domain publication?

[OutboxIngestionEventPublisherAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/messaging/OutboxIngestionEventPublisherAdapter.java) · The adapter translates an ingestion event into an enqueue command. The ingestion service need not know broker serialization.

**Try it** — Could you send directly? Write a counterexample before reading the answer key.

### How do idempotent consumers work?

[JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java) · Persist a group-specific event identity once. A unique claim gates the associated transactional effect.

**Try it** — When can replay repeat an effect? Write a counterexample before reading the answer key.

### What loads a cache miss?

[RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java) · A supplied loader reads the authoritative source. A lock and second lookup reduce repeated local loads.

**Try it** — Why avoid write-through here? Write a counterexample before reading the answer key.

### Why separate a breaker from retries?

[UnifiedCircuitBreakerAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/circuitbreaker/UnifiedCircuitBreakerAdapter.java) · A breaker rejects calls when recent outcomes indicate trouble. Retries instead repeat selected attempts and can amplify load.

**Try it** — Why keep state local? Write a counterexample before reading the answer key.

### How does optimistic locking differ from row claiming?

[JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java) · The update checks an expected version while writing. A stale editor loses the update without holding a lock during human work.

**Try it** — When prefer pessimistic locking? Write a counterexample before reading the answer key.

### How does a bulkhead isolate a provider?

[ProviderResilienceGuard](../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java) · It constrains concurrent execution around a slow dependency. Timeouts limit waiting while isolation bounds simultaneous pressure.

**Try it** — Could a timeout alone do that? Write a counterexample before reading the answer key.

## Pattern sketches

Each arrow means uses or selects unless marked as implementation. Read left to right for runtime flow.

```mermaid
classDiagram
DetectionEngineService --> DetectionStrategyRegistry
DetectionStrategyRegistry --> DetectionStrategy
```

```mermaid
classDiagram
LogIngestionService --> LogEventFactory
LogEventFactory --> LogEvent
```

```mermaid
classDiagram
OpenAiProviderAdapter --> OpenAiChatOptionsBuilder
OpenAiChatOptionsBuilder --> OpenAiChatModel
```

```mermaid
classDiagram
UserManagementService --> UserRepositoryPort
UserRepositoryPort <|.. UserPersistenceAdapter
```

```mermaid
classDiagram
DetectionEpisodeRecovered --> DetectionEpisodeRecoveryEventListener
DetectionEpisodeRecoveryEventListener --> RecordIncidentDetectionRecoveryUseCase
```

```mermaid
classDiagram
LogEventFactory --> LogValidationChain
LogValidationChain --> LogValidationRule
```

```mermaid
classDiagram
DashboardAggregationService --> DashboardQueryPort
DashboardQueryPort <|.. JdbcDashboardQueryAdapter
```

```mermaid
classDiagram
LogIngestionService --> OutboxIngestionEventPublisherAdapter
OutboxIngestionEventPublisherAdapter --> EnqueueOutboxEventUseCase
```

```mermaid
classDiagram
EventProcessingService --> ConsumerReceiptRepositoryPort
ConsumerReceiptRepositoryPort <|.. JdbcConsumerReceiptRepositoryAdapter
```

```mermaid
classDiagram
ProjectLifecycleService --> DistributedCachePort
DistributedCachePort <|.. RedisCacheAsideAdapter
```

```mermaid
classDiagram
UnifiedCircuitBreakerAdapter --> CircuitBreakerState
CircuitBreakerState --> CircuitBreakerPolicy
```

```mermaid
classDiagram
IncidentLifecycleService --> IncidentRepositoryPort
IncidentRepositoryPort <|.. JdbcIncidentRepositoryAdapter
```

```mermaid
classDiagram
OpenAiProviderAdapter --> ProviderResilienceGuard
ProviderResilienceGuard --> Semaphore
```

```mermaid
classDiagram
OutboxPublishCoordinator --> BackoffCalculator
BackoffCalculator --> Duration
```

The builder label abbreviates the nested options builder. For retry see [10 transactional outbox](10-transactional-outbox.md). Constructor injection is illustrated in [04 spring boot mastery](04-spring-boot-mastery.md). The enum transition matrix is a state machine. There is insufficient evidence for separate GoF State objects or a Specification pattern from query filtering alone.
