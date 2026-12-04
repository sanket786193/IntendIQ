# Messaging Database Schema (Flyway V5)

Defined in [V5__init_messaging_and_outbox_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V5__init_messaging_and_outbox_schema.sql).

## 1. Entity Relationship Diagram

```mermaid
erDiagram
    LOG_EVENTS ||--o| OUTBOX_EVENTS : "aggregate_id (atomic TX, no cascade delete)"
    OUTBOX_EVENTS {
        uuid id PK
        varchar event_type
        int schema_version
        varchar aggregate_type
        uuid aggregate_id
        uuid project_id
        uuid service_id
        varchar topic
        varchar partition_key
        jsonb payload
        varchar status
        int attempt_count
        timestamptz next_attempt_at
        varchar claimed_by
        uuid claim_token
        timestamptz claimed_until
        timestamptz created_at
        timestamptz published_at
        text last_error
        int replay_count
        bigint version
    }
    CONSUMER_RECEIPTS {
        varchar consumer_name PK
        uuid event_id PK
        varchar topic
        int partition_number
        bigint kafka_offset
        timestamptz processed_at
    }
    PROCESSED_LOG_PROJECTIONS {
        uuid event_id PK
        uuid log_id UK
        uuid project_id
        uuid service_id
        varchar environment
        varchar level
        varchar source_event_id
        varchar correlation_id
        varchar trace_id
        timestamptz occurred_at
        timestamptz processed_at
    }
```

## 2. Retention Interaction with Phase 04 `log_events`

- `outbox_events` has **no** cascading foreign key to `log_events` and embeds a self-contained bounded JSONB `EventEnvelope` snapshot. Purging old `log_events` after 30 days does not corrupt pending or failed outbox records awaiting publication or replay.
- `OutboxAndReceiptRetentionService` deletes **only** `PUBLISHED` rows older than `outbox.published-retention` (`7d`) in bounded `500`-row batches, preserving `PENDING` and `FAILED` rows indefinitely for operator recovery.
- `consumer_receipts` retention defaults to `30d`, exceeding Kafka topic retention (`7d`) and `PUBLISHED` outbox retention (`7d`) so late redeliveries cannot replay already-processed events cleanly.
