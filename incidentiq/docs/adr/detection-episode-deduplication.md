# ADR: Detection Episode Deduplication & Cooldown Separation

## Status
Accepted (Phase 06)

## Decision
Separate active episode deduplication (enforced via `detection_states` `FOR UPDATE` locks and partial unique index `uq_detection_candidates_active_episode`) from notification cooldown (`last_emitted_at + cooldown_seconds`). Additional errors during an active episode update the existing candidate and evidence without creating new candidates or emitting duplicate `INCIDENT_DETECTED` events.
