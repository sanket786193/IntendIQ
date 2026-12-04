# Detection Troubleshooting Guide

| Symptom | Diagnostic Check / Remedy |
|---|---|
| `ERROR_RATE` or `LATENCY_THRESHOLD` rule never fires on app logs | Verify logs include `attributes.eventCategory = "HTTP_REQUEST_COMPLETED"` plus valid `httpStatus` / non-negative `durationMs`. Ordinary `INFO`/`ERROR` logs intentionally do not count as HTTP request completions. |
| Active episode never transitions to `RECOVERED` | Recovery requires **measured non-silent traffic** (`minimumRecoverySamples` or service heartbeat) below `recoveryThreshold` for `recoveryDurationSeconds`. Ingestion silence never marks healthy recovery. |
| Events excluded cleanly (`incidentiq.detection.events.late`) | Incoming `occurredAt` is older than `now - windowSeconds - allowedLateness` (`2m` default). Use `/simulate` for historical replay evaluation. |
