# ADR: Persistent PostgreSQL Detection State Over Redis/Kafka Streams

## Status
Accepted (Phase 06)

## Decision
Persist `detection_rules`, exact sliding-window `detection_observations`, locked `detection_states`, `detection_candidates`, and `detection_evidence` inside PostgreSQL, keeping one transactional boundary with `consumer_receipts` and `outbox_events`. Avoid introducing Redis or Kafka Streams in Phase 06 while keeping domain algorithms abstracted cleanly behind outbound ports.
