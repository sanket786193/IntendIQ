# Runbook: Kafka Broker Failure & Producer Timeouts

## Impact
- Synchronous log ingestion returns `202 Accepted` because PostgreSQL transactions commit before outbox dispatch.
- Pending `outbox_events` accumulate safely in PostgreSQL with exponential backoff retries (`1s` -> `5m`, jittered).

## Recovery Steps
1. Check `docker compose ps kafka` and broker logs for KRaft/controller quorum or disk errors.
2. Monitor `incidentiq_outbox_pending` and `/actuator/health` -> `outboxBacklog`.
3. Once broker returns, avoid thundering herd: `OutboxPublishCoordinator` drains bounded batches (`batch-size: 100`, `max-concurrent-sends: 8`).
