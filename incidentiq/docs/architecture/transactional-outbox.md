# Transactional Outbox Pattern & Claim State Machine

## 1. Ingestion Transaction Sequence

```mermaid
sequenceDiagram
    participant LogSvc as LogIngestionService (@Transactional)
    participant LogRepo as JdbcLogEventRepositoryAdapter
    participant Outbox as OutboxEnqueueService (MANDATORY TX)
    participant DB as PostgreSQL

    LogSvc->>LogRepo: insertSingle / insertBatch (ON CONFLICT DO NOTHING)
    LogRepo-->>LogSvc: Newly inserted LogEvent(s) only
    LogSvc->>Outbox: enqueueLogIngestedBatch(newEvents)
    Outbox->>DB: INSERT INTO outbox_events ... ON CONFLICT DO NOTHING
    Note over LogSvc,DB: Commit succeeds atomically or rolls back BOTH tables
```

## 2. Outbox Status State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING: Atomic insert in ingestion TX
    PENDING --> PROCESSING: Claimed via FOR UPDATE SKIP LOCKED + claim_token
    PROCESSING --> PUBLISHED: Kafka ack received + claim_token matches
    PROCESSING --> PENDING: Retryable failure -> backoff + next_attempt_at
    PROCESSING --> PENDING: Lease expired (claimed_until < now) & attempts < max
    PROCESSING --> FAILED: Non-retryable error or attempts >= maxAttempts
    FAILED --> PENDING: Admin controlled replay (replay_count < maxReplayCount)
```

## 3. Concurrency & Fencing Protection

1. `claimPendingBatch` claims `limit` due rows in a dedicated short `TransactionTemplate` block using `FOR UPDATE SKIP LOCKED` and assigns a fresh `claimToken` (`UUID`) and `claimedUntil` lease.
2. Locks release immediately when the claim transaction commits — database locks are **never** held during Kafka network calls.
3. Every terminal update (`markPublished`, `scheduleRetry`, `markFailed`) predicates on `WHERE id = ? AND status = 'PROCESSING' AND claim_token = ?`. If a worker stalls past `claimedUntil` and another node reclaims the row, the stale worker is fenced out safely.
4. `recoverExpiredClaims` resets expired `PROCESSING` claims back to `PENDING` (or `FAILED` once `attempt_count + 1 >= maxAttempts`).
