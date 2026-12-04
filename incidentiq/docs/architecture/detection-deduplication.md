# Detection Correlation, Candidate Deduplication, Cooldown & Recovery

## 1. Episode State Machine & Active Uniqueness

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> ACTIVE: Threshold breached -> insertActive + emit INCIDENT_DETECTED
    ACTIVE --> ACTIVE: Further violations -> updateActiveObservation + bounded evidence (no second emit)
    ACTIVE --> RECOVERED: Healthy & non-silent traffic sustained >= recoveryDurationSeconds
    RECOVERED --> ACTIVE: New breach -> new episode (notification suppressed if inside cooldownSeconds)
```

- PostgreSQL `uq_detection_state_group` + `SELECT ... FOR UPDATE` row locking in deterministic `rule.id` order guarantees concurrent Kafka workers cannot create duplicate active episodes.
- Partial unique index `uq_detection_candidates_active_episode` enforces at most one `ACTIVE` candidate per `(project_id, service_id, environment, rule_id, rule_revision, fingerprint)` at the storage layer.

## 2. Measured Recovery vs Silence

`DetectionRecoveryService` refuses to mark an `ACTIVE` episode as `RECOVERED` on silence (`totalSamples == 0` for `ERROR_RATE`/`LATENCY_THRESHOLD` or missing service heartbeat observations in `ERROR_COUNT`/`CRITICAL_EVENT`). Recovery requires both measured non-silent traffic below `recoveryThreshold` and sustained duration `>= recoveryDurationSeconds`.
