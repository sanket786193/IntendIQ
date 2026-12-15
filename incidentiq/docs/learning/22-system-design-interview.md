# 22 system design interview

[Contents](README.md) · [23 interview question bank](23-interview-question-bank.md) →

## Start by asking about loss, tenancy and delay

A service team needs authenticated ingestion, scoped search, threshold detection, human response, notifications and optional evidence-based AI. Clarify retention, peak burst, permissible delay, isolation and recovery objectives. Require durable acceptance, bounded retries, explainable rules and audited access. Separate synchronous API latency from detection freshness.

**Hypothetical sizing only.** At 100 events/s and 1 KiB each, 8,640,000 events/day consume about 8.24 GiB raw. Seven days are about 57.7 GiB before indexes, WAL, outbox, observations, broker retention and backups. At 10×, raw storage grows 10×. A 15-minute broker outage adds 90,000 intents at baseline. At 150/s drain and 100/s continued arrivals that backlog needs 30 minutes. Verify actual payload sizes and sustained rates before sizing. For 100,000 768-dimensional float32 vectors, raw coordinates alone need about 293 MiB.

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
### Request and consistency boundaries

```mermaid
sequenceDiagram
    Service->>API: POST /api/v1/logs/ingest with API key
    API->>Postgres: Log plus outbox intent
    API-->>Service: 201 or duplicate 200
    Publisher->>Kafka: Service keyed event
    Kafka->>Detection: Process under receipt
    Detection->>Postgres: Window state, candidate and intent
    Publisher->>Kafka: Incident detected
    Kafka->>Incident: Check project and episode
    Incident->>Postgres: Case, evidence and timeline
    Responder->>API: Read and transition with current version
```


## Low-level defense

Start with [LogIngestionController](../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java) and [IncidentController](../../src/main/java/com/incidentiq/incident/infrastructure/web/controller/IncidentController.java). Use the verified service principal for ingestion. For humans require project membership and object scope. Store relational identities, scope and timestamps separately from JSONB event payloads. Use unique receipts, serialized group decisions and optimistic edits. Kafka decouples consumers but replay and retention need explicit policies. Cache derived views only after permission checks. Recover expired leases, verify database restores and reconcile remote side effects. Monitor accepted-to-detected age, pool pressure and backlog in addition to HTTP errors.

## Pushback

**Why a modular monolith?** Local transactions and one deployment simplify consistency. Shared resources and coordinated releases become costly when indexing or inference dominates. First isolate pools. Extract a worker only with measured need and an explicit event contract.

**What breaks at 10×?** There is no measured first bottleneck. Compare hot group lock waits, database writes per event, broker partition skew and worker saturation under a controlled ramp. Fix F1 first. Partition by a stable ordering unit, bound scans and scale independently where evidence supports it.

**What can AI promise?** A scoped, validated hypothesis. Compare labeled retrieval metrics before changing embeddings. Require human review for causality. Show the gap between durable job creation, provider completion and useful analysis. Account for [F1](findings.md) before presenting automatic fan-out.

**How recover?** Quiesce writes, restore to isolation, verify migration state and tenant samples, compare receipt horizons with offsets, account for sent notifications, resume workers gradually and verify new evidence reaches a case. Use the five crash diagrams in [10 transactional outbox](10-transactional-outbox.md).
