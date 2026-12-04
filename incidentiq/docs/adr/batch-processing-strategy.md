# ADR: Batch Processing & Partial Acceptance Strategy

## Status
Accepted (Phase 04)

## Context
A log shipper buffer of 100–500 events may occasionally contain one malformed entry (e.g., an invalid `traceId` or oversized attribute) alongside 99 valid production error logs. Rejecting the entire batch causes alert blind spots.

## Decision
1. Enforce a hard HTTP payload cap of `2 MiB` before JSON deserialization (`IngestionPayloadSizeFilter`) and a max batch size of `500` events (`400` if `0` or `> 500`).
2. Validate, normalize, sanitize, and fingerprint every item independently within `LogIngestionService.ingestBatch`, recording indexed `BatchItemError` entries for invalid items or in-batch conflicts without aborting valid siblings.
3. Deduplicate identical `(eventId, contentFingerprint)` occurrences within the same batch before issuing chunked multi-row parameterized PostgreSQL `INSERT ... ON CONFLICT DO NOTHING RETURNING event_id` statements (configured via `incidentiq.ingestion.persistence.batch-size`, default `200`).
4. Return `200 OK` with `{ received, inserted, duplicates, rejected, errors }`.

## Consequences
- Maximizes log durability under noisy client inputs while bounding database round-trips and heap pressure.
