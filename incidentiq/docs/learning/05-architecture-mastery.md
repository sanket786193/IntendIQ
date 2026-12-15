# 05 architecture mastery

[Contents](README.md) · [06 design patterns](06-design-patterns.md) →

```mermaid
flowchart LR
 UI[React] --> Edge[Nginx]
 Agent[Log producer] --> Edge
 Edge --> Boot[Spring Boot]
 Boot --> DB[(PostgreSQL + pgvector)]
 Boot --> Cache[(Redis)]
 DB --> Poll[Outbox coordinator]
 Poll --> Broker[Kafka]
 Broker --> Rules[Detection]
 Rules --> DB
 Broker --> Inc[Incident listener]
 Inc --> DB
 Broker -. F1 affects lifecycle delivery .-> Jobs[AI / RAG / notifications]
 Jobs --> DB
 Jobs --> Providers[Model and channel providers]
```

The boxes for polling, rules, incidents and jobs run inside the same backend. Package boundaries and [ArchitectureFitnessTest](../../src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java) make dependency direction reviewable. A shared database simplifies atomic log and outbox writes. The trade is coordinated releases, shared resource contention and the possibility of bypassing ports with SQL. Separate services add network and migration costs. Split indexing first only if independent resource demand, ownership or release cadence warrants the operational burden.

```mermaid
flowchart LR
 Controller --> IngestLogUseCase
 LogIngestionService -. implements .-> IngestLogUseCase
 LogIngestionService --> LogEventFactory
 LogIngestionService --> LogEventRepositoryPort
 JdbcLogEventRepositoryAdapter -. implements .-> LogEventRepositoryPort
 JdbcLogEventRepositoryAdapter --> PostgreSQL
```

An input port describes an action. An output port describes what the action needs. Runtime calls reach infrastructure while source-level dependencies point toward the contract. A unit test can supply a fake repository. Database locking still needs integration tests.

## Tactical DDD

[UserId](../../src/main/java/com/incidentiq/user/domain/model/UserId.java) is a value object whose UUID determines equality. [Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java) retains identity while state changes and acts as a root for its transition invariants. [IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java) expresses domain rules without a web dependency. Collaboration and timeline persistence also rely on application coordination, so avoid claiming every table is encapsulated inside one aggregate. DetectionEpisodeRecovered is a local fact. EventEnvelope is a transport representation. Project and incident vocabulary suggest context boundaries, with shared storage limiting independence.

## SOLID as questions

- Single responsibility — change fingerprint normalization in ErrorFingerprintGenerator without editing Kafka decoding.
- Open/closed — a DetectionStrategy extends evaluation. Registry and enum changes mean extension is only partial.
- Liskov — Ollama and OpenAI should preserve the provider response and error contract. Verify malformed output and timeout behavior for both.
- Interface segregation — the controller receives distinct single and batch ingestion ports although one service implements both.
- Dependency inversion — UserRepositoryPort shields callers from UserPersistenceAdapter. Test with a fake, then test the adapter separately.
