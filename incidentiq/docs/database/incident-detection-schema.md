# Incident Detection Schema (Flyway V6)

Defined in [V6__init_incident_detection_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V6__init_incident_detection_schema.sql).

- `detection_rules`: Project/service-scoped rule definitions, JSONB conditions/thresholds/recovery, `revision`, optimistic locking `version`, partial unique name constraint `uq_detection_rules_project_name_nonarchived`.
- `detection_observations`: Bounded `(windowStart, windowEnd]` observation store keyed by `(rule_id, rule_revision, grouping_fingerprint, dedup_key)` with `idx_detection_obs_window_lookup` and `idx_detection_obs_occurred_at` cleanup index.
- `detection_states`: Persistent locked episode state per group (`uq_detection_state_group`), tracking `active_episode_id`, `last_observation_at`, `last_emitted_at`, `recovery_candidate_since`.
- `detection_candidates`: Active & recovered episode snapshots (`uq_detection_candidates_active_episode` partial unique index).
- `detection_evidence`: Sanitized summary snapshots (`uq_detection_evidence_candidate_log`, bounded by `max-evidence-per-candidate`) so Phase 04 `log_events` retention never destroys detection history.
