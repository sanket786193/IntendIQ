# ADR: Event Delivery Guarantees & Reliability Boundaries

## Status
Accepted (Phase 05)

## Decision & Explicit Guarantees

| Stage | Guarantee | Mechanism |
|---|---|---|
| Log Ingestion REST API | Durable PostgreSQL commit before `201`/`200` | `@Transactional` across `log_events` + `outbox_events` |
| Outbox Publication | At-least-once delivery | Broker ack (`acks=all`) required before `PUBLISHED`; crash mid-ack republishes on lease expiry |
| Kafka Consumption | At-least-once processing attempts + idempotent DB effects | `MANUAL_IMMEDIATE` offset commit only after PostgreSQL TX (`consumer_receipts` + projection) commits |
| Ordering | Per-partition append order (best-effort across retries) | `projectId:serviceId` key; retries or concurrent claim workers can reorder relative to `occurredAt` |

## Explicit Non-Claims
- IncidentIQ does **not** claim global cross-partition ordering, distributed two-phase commit ("exactly-once across Postgres and Kafka"), or recovery of events expired past both DB and Kafka retention limits.
