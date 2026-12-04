# ADR: Polling Transactional Outbox Pattern Over Debezium CDC

## Status
Accepted (Phase 05)

## Context
Publishing to Kafka directly inside an ingestion method either risks publishing rolled-back database writes (dual-write inconsistency) or fails ingestion requests during broker outages.

## Decision
- Insert `log_events` and self-contained JSONB `outbox_events` atomically within one Spring `@Transactional` boundary (`OutboxEnqueueService` with `Propagation.MANDATORY`).
- Poll due `PENDING` records using `OutboxPublisherLifecycle` and PostgreSQL `FOR UPDATE SKIP LOCKED` with per-batch `claim_token` fencing leases, releasing database locks before awaiting Kafka broker acks.
- Defer Debezium / Kafka Connect CDC until extreme multi-tenancy volume requires log-based tailing.

## Consequences
- Zero external CDC cluster needed in Phase 05.
- Bounded latency overhead (~`poll-interval=1s`) and clean lease recovery on crash.
- At-least-once publication requires downstream idempotent consumers (`consumer_receipts`).
