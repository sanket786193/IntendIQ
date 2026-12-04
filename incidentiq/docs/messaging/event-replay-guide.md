# Controlled Event Replay Guide

## 1. Architecture & Safeguards

```mermaid
sequenceDiagram
    participant Admin as Platform ADMIN (JWT)
    participant Ctrl as AdminEventReplayController
    participant Svc as EventReplayService
    participant Receipts as consumer_receipts
    participant Outbox as outbox_events
    participant Audit as RecordResourceAuditUseCase

    Admin->>Ctrl: POST /api/v1/admin/messaging/replay/{id} {"reason":"..."}
    Ctrl->>Svc: replayFailedOutboxEvent(id, adminId, reason)
    Svc->>Svc: Verify status==FAILED, allowed topic, replayCount < max, valid schema
    Svc->>Receipts: existsByConsumerAndEventId(consumerGroupId, eventId)?
    alt Already processed
        Svc->>Audit: EVENT_REPLAY_REQUESTED (skippedAlreadyProcessed=true)
        Svc-->>Admin: 200 SKIPPED_ALREADY_PROCESSED
    else Eligible for replay
        Svc->>Outbox: FAILED -> PENDING (replay_count+1, keep original eventId)
        Svc->>Audit: EVENT_REPLAY_REQUESTED (SUCCESS)
        Svc-->>Admin: 200 PENDING (picked up by OutboxPublisherLifecycle)
    end
```

## 2. Hard Safety Rules

1. **Authorized `ADMIN` Only**: Protected at `/api/v1/admin/**` + `@PreAuthorize("hasRole('ADMIN')")`.
2. **Original Identity Preserved**: Never mutates `eventId` to bypass `consumer_receipts` deduplication; never deletes `consumer_receipts` automatically.
3. **Bounded Replay Budget**: Enforces `incidentiq.messaging.max-replay-count` (`5` default) to prevent infinite replay loops.
4. **Historical Backfill After Kafka Retention Expiry**: If Kafka retention (`7d`) expires and `outbox_events` was purged past `published-retention`, a dedicated Phase 06+ backfill job can query PostgreSQL `log_events` (retained `30d`) directly using keyset pagination; `log_events` remains the durable source of truth.
