# ADR: Event-Time Evaluation & Per-Service Watermark Lateness Policy

## Status
Accepted (Phase 06)

## Decision
Evaluate sliding windows over exact `occurredAt` timestamps within `(windowEnd - duration, windowEnd]` using per-`(project, service, environment)` `last_observation_at` watermarks and bounded `allowedLateness` (`2m` default). Events arriving beyond `now - windowSeconds - allowedLateness` are excluded from live detection and counted in `incidentiq.detection.events.late`, preventing historical backfills or one noisy service's clock skew from corrupting unrelated services.
