# ADR: Ingestion Idempotency & Conflict Detection

## Status
Accepted (Phase 04)

## Context
Log shippers frequently retry requests after transient network timeouts or load-balancer resets. Blindly rejecting retries breaks retry loops, while blindly ignoring differing payloads sharing the same `eventId` silently corrupts audit/debug integrity.

## Decision
1. Enforce `CONSTRAINT uq_log_service_event UNIQUE (service_id, event_id)` in PostgreSQL so identical `eventId` values remain isolated across distinct monitored services while unique within any single service.
2. Compute a deterministic SHA-256 `content_fingerprint` across `serviceId`, `eventId`, normalized/sanitized payload fields, and recursively sorted `attributes`.
3. Persist via atomic `INSERT INTO log_events (...) VALUES (...) ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id`.
4. For any `eventId` omitted from `RETURNING`, query the persisted `(id, content_fingerprint, ingested_at)` row:
   - Matching fingerprint -> classify as idempotent `DUPLICATE` (`200 OK` on single ingestion, counted in `duplicates` in batch).
   - Mismatched fingerprint -> raise `LogEventConflictException` (`409 Conflict` on single ingestion, `CONFLICTING_EVENT_ID` item error in batch).

## Consequences
- Race-free under concurrent duplicate deliveries without distributed locks or serialization failures.
- Re-sending exact batches is safe and idempotent.
