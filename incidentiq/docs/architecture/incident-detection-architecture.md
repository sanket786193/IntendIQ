# Incident Detection Architecture (Phase 06)

## 1. End-to-End Deterministic Detection Flow

```mermaid
flowchart TD
    Kafka["Kafka: incidentiq.logs.ingested.v1"] --> Consumer["KafkaDetectionLogConsumer (group: incidentiq-incident-detection-v1)"]
    Consumer --> Engine["DetectionEngineService (@Transactional)"]
    Engine --> Receipt[("consumer_receipts (ON CONFLICT DO NOTHING)")]
    Engine --> Rules["Active Rules Resolver (sorted by rule.id)"]
    Rules --> Strategy["DetectionStrategyRegistry (ERROR_COUNT / ERROR_RATE / LATENCY / CRITICAL)"]
    Strategy --> Obs[("detection_observations (exact half-open window)")]
    Strategy --> State[("detection_states (SELECT ... FOR UPDATE)")]
    State --> Cand[("detection_candidates + detection_evidence")]
    Cand -->|"New Active Episode (not in cooldown)"| Outbox[("outbox_events: INCIDENT_DETECTED")]
    Outbox --> OutKafka["Kafka: incidentiq.incidents.detected.v1"]
```

## 2. Separation from Phase 07 Incident Lifecycle

Phase 06 stops cleanly at deduplicated `DetectionCandidate` episodes (`ACTIVE` / `RECOVERED`) and outbound `INCIDENT_DETECTED` events. Human assignment, acknowledgment, escalation policies, and manual incident resolution remain strictly deferred to Phase 07 (`incident` module).
