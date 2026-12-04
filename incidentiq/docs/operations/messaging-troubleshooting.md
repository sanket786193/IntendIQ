# Messaging Troubleshooting Guide

## Common Failure Symptoms & Remedies

| Symptom | Likely Cause | Diagnostic Check / Action |
|---|---|---|
| `outboxBacklog` health shows `messagingState=DEGRADED` | Kafka broker unreachable or slow | `incidentiq.outbox.pending` & `incidentiq.outbox.oldest.pending.age`; verify broker connectivity (`localhost:9092`). Ingestion HTTP API remains healthy and durable in PostgreSQL. |
| Outbox stuck in `PROCESSING` | Publisher instance crashed before updating DB | `OutboxPublisherLifecycle` recovers leases where `claimed_until < now` automatically on next poll cycle (`60s` default lease). |
| Consumer records jumping straight to `.DLT` | `InvalidEventEnvelopeException` or `UnsupportedEventSchemaException` | Inspect `X-Failure-Classification` header & `sanitizedError` on DLT record; verify producer `schemaVersion` matches deployed `EventHandlerRegistry`. |
| Shutdown takes several seconds | In-flight Kafka sends / poll drain | Bounded by `spring.lifecycle.timeout-per-shutdown-phase=20s` and `OutboxPublisherLifecycle` executor termination wait (`sendTimeout + 2s`). Unacked publishes remain `PROCESSING` and recover cleanly on startup. |
| High consumer duplicate metric | Normal after broker ack / offset commit crash | Verify `incidentiq.kafka.consumer.duplicates`; `consumer_receipts` prevents duplicate `processed_log_projections` rows. |
