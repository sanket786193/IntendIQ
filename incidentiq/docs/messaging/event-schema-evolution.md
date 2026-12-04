# Event Schema Evolution Policy

IncidentIQ intentionally avoids an external Schema Registry in Phase 05 in favor of explicit versioned envelopes (`eventType` + integer `schemaVersion`) validated by `EventEnvelopeValidator` and dispatched deterministically by `EventHandlerRegistry`.

## Backward-Compatible Changes (No Version Bump Needed)
- Adding optional/nullable fields inside an existing `payload` type (e.g., new diagnostic metadata ignored by older Jackson consumers).
- Adding new enum values to `EventType` paired with a dedicated topic or new `EventHandler` implementation.

## Breaking Changes (`schemaVersion` Bump Required)
- Removing, renaming, or changing the type/semantics of an existing field.
- Requires incrementing `schemaVersion` (e.g. `1 -> 2`), registering a parallel `EventHandler` supporting `(eventType, 2)` during consumer rollout, and deploying consumers *before* flipping producers to emit `v2`.

## Replay Across Schema Changes
- Replaying historical `v1` events after a `v2` rollout requires keeping the `v1` handler active (or upcasting `v1 -> v2` deterministically inside `JacksonEventEnvelopeCodec`) so older outbox/DLT envelopes do not fail as `UnsupportedEventSchemaException`.
