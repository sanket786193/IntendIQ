# Investigation Job Lifecycle & Concurrency Control

## Durable State Machine (`InvestigationJob`)

Transitions are enforced in pure domain code by `InvestigationTransitionPolicy` and `InvestigationJob`:

```mermaid
stateDiagram-v2
    [*] --> QUEUED
    QUEUED --> RUNNING : claim(workerId, claimToken, leaseUntil)
    QUEUED --> CANCELLED : cancel()
    RUNNING --> COMPLETED : markCompleted(claimToken)
    RUNNING --> RETRY_SCHEDULED : scheduleRetry(claimToken) / recoverExpiredLease()
    RUNNING --> FAILED : markFailed(claimToken) / recoverExpiredLease() [maxAttempts reached]
    RUNNING --> CANCELLED : cancel()
    RETRY_SCHEDULED --> RUNNING : claim(workerId, claimToken, leaseUntil)
    RETRY_SCHEDULED --> CANCELLED : cancel()
```

Terminal states (`COMPLETED`, `FAILED`, `CANCELLED`) do not transition further; retrying a `FAILED` or `CANCELLED` job creates a new manual `InvestigationJob` with `investigationType = REANALYSIS`.

## Leasing, Optimistic Locking, and Worker Safety

| Mechanism | Purpose | Implementation |
| --- | --- | --- |
| `FOR UPDATE SKIP LOCKED` | Prevent multiple workers from claiming the same pending job | `JdbcInvestigationRepositoryAdapter.claimPendingBatch` / `claimSpecificJob` |
| Worker Lease (`claim_token`, `claimed_by`, `claimed_until`) | Detect crashed workers whose lease expired without leaving jobs stuck in `RUNNING` | `BoundedInvestigationWorkerScheduler` -> `recoverExpiredLeases()` |
| Lease Verification on Commit | Reject stale workers that resume after lease expiration or user cancellation | `updateJobWithLeaseCheck(job, expectedClaimToken, expectedVersion)` |
| Automatic Event Deduplication | Prevent duplicate automatic investigations on Kafka redelivery | Unique index `uq_investigation_jobs_auto_event (incident_id, trigger_event_id, context_revision)` |
| Manual Request Idempotency | Safe HTTP client retries with `Idempotency-Key` | Unique index `uq_investigation_jobs_manual_idempotency (project_id, incident_id, idempotency_key)` |
