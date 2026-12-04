# Idempotent Consumer Pattern

## 1. Deduplication Sequence

Because the Outbox Publisher implements **at-least-once** delivery (e.g., if the broker acknowledges a publish right before the app crashes before marking `PUBLISHED`), or Kafka crashes before committing consumer offsets, consumers must tolerate duplicate deliveries safely.

```mermaid
sequenceDiagram
    participant Listener as KafkaLogIngestedConsumer
    participant Proc as EventProcessingService (@Transactional)
    participant Receipts as consumer_receipts
    participant Handler as LogIngestedEventHandler

    Listener->>Proc: processRecord(rawJson, topic, partition, offset)
    Proc->>Proc: Peek metadata, resolve handler, validate schema & size
    Proc->>Receipts: INSERT ... ON CONFLICT (consumer_name, event_id) DO NOTHING RETURNING event_id
    alt Receipt inserted (first time for consumerGroupId)
        Proc->>Handler: handle(envelope) -> saveProjection()
        Proc-->>Listener: PROCESSED (TX committed)
        Listener->>Listener: ack.acknowledge()
    else Receipt already exists (duplicate)
        Proc-->>Listener: DUPLICATE (skip side effects, increment metric)
        Listener->>Listener: ack.acknowledge()
    end
```

## 2. Failure & Rollback Guarantees

- **Business Failure Rollback**: `consumer_receipts` insert and `processed_log_projections` insert execute inside one PostgreSQL `@Transactional` boundary. If handler persistence fails, PostgreSQL rolls back the receipt too so retries are not skipped mistakenly.
- **Consumer Crash Before Offset Commit**: When Kafka redelivers the uncommitted message, `consumer_receipts` already contains `(consumer_name, event_id)`, so the consumer skips the handler and commits the Kafka offset.
- **Per-Consumer Isolation**: Deduplication is keyed by `(consumer_name, event_id)`, so future Phase 06 consumers (`incidentiq-incident-detection-v1`, `incidentiq-ai-analysis-v1`) independently process the exact same events.
