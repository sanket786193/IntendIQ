# Event-Driven Architecture (Phase 05)

## 1. Overview

IncidentIQ decouples high-throughput synchronous log ingestion (`POST /api/v1/logs/ingest`, `/batch`) from asynchronous downstream processing using **Apache Kafka** paired with the **Transactional Outbox Pattern** and **Idempotent Consumer Pattern** inside PostgreSQL.

```mermaid
flowchart TD
    Client["External Service Shipper"] --> API["Log Ingestion REST API"]
    API --> Auth["API Key Auth & Validation"]
    Auth --> TX["Single PostgreSQL Transaction"]
    TX --> LogTbl[("log_events")]
    TX --> OutboxTbl[("outbox_events (PENDING)")]
    OutboxTbl --> Poller["OutboxPublisherLifecycle (Claim + Ack)"]
    Poller --> Kafka["Apache Kafka: incidentiq.logs.ingested.v1"]
    Kafka --> Consumer["KafkaLogIngestedConsumer"]
    Consumer --> Idem["PostgreSQL TX: consumer_receipts + handler"]
    Idem -->|"Success"| Proj[("processed_log_projections")]
    Idem -->|"Transient Failure"| Retry["Exponential Backoff (3 Retries)"]
    Retry -->|"Exhausted / Non-Retryable"| DLT["incidentiq.logs.ingested.v1.DLT"]
```

## 2. Architectural Guarantees

- **PostgreSQL Source of Truth**: HTTP `201 Created` / `200 OK` is returned only after both `log_events` and `outbox_events` commit atomically.
- **Ingestion Resilience**: Kafka outages accumulate `PENDING` rows in `outbox_events` without failing authenticated ingestion APIs; `/actuator/health` reports `messagingState=DEGRADED` once `pendingCount` crosses threshold while keeping liveness `UP`.
- **At-Least-Once Delivery + Idempotent Processing**: Broker acks gate `PUBLISHED` transitions; consumer offsets are committed (`MANUAL_IMMEDIATE`) only after the PostgreSQL transaction (`consumer_receipts` + projection) commits.
- **Future Detection Decoupling (Phase 06)**: Upcoming `detection`, `analysis`, and `notification` modules will register their own independent Kafka consumer groups (`incidentiq-incident-detection-v1`, `incidentiq-ai-analysis-v1`, `incidentiq-notification-v1`) on the same topics without modifying `ingestion`.
