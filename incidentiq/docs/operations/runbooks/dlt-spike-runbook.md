# Runbook: Dead-Letter Topic (DLT) Spike

## Detection Signals
- Rising `incidentiq_kafka_consumer_dead_letter_total` or `incidentiq_notifications_deliveries_dlq_total`.

## Triage Steps
1. Inspect messages on `*.v1.DLT` topics (`logs.ingested.v1.DLT`, `incidents.detected.v1.DLT`, `notifications.requested.v1.DLT`).
2. Classify poison pills (`NonRetryableEventException` schema mismatch) vs transient dependency exhaustion (`maxAttempts` exceeded).
3. Replay recoverable events via admin/ops replay tooling respecting `max-replay-count: 5`.
