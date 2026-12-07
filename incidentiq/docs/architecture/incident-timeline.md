# Incident Timeline Architecture

## Audit-Oriented Append History

The `incident_timeline` table provides a chronological operational narrative of an incident without implementing full Event Sourcing (state remains materialized in `incidents` + `incident_response_cycles`).

## Ordering & Consistency

- Timeline entries are persisted inside the exact same PostgreSQL transaction as the mutating domain operation and outbox event.
- Queries order deterministically by `(occurred_at ASC, id ASC)` with cursor pagination support (`cursor=<base64url>`).
- System-driven deduplicated entries (automatic creation, detection association, detection recovery) specify a `(incident_id, dedup_key)` partial unique index so Kafka retries or duplicate signals never duplicate timeline history.
- Timeline records are immutable to REST API clients and exclude secrets/raw unredacted stack traces.
