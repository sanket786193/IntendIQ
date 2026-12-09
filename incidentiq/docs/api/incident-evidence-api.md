# Incident Evidence API Reference

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}/evidence`

## Endpoints

- `GET /evidence?page=0&size=50` — List bounded sanitized evidence attached to the incident (`VIEW_INCIDENTS`).
- `POST /evidence` — Attach sanitized evidence (`MANAGE_INCIDENTS`, max `incidentiq.incident.limits.max-evidence-per-incident` = `100`).

## Supported Evidence Types

- `LOG_EVENT`: Validates `sourceResourceId` belongs to the same `projectId`, `serviceId`, and `environment` via `LogHistoryQueryPort`, and stores a bounded sanitized copy so 30-day log retention never invalidates incident records.
- `DETECTION_CANDIDATE`: Validates candidate ownership in `projectId` via `DetectionQueryPort`.
- `TRACE_REFERENCE`, `MANUAL_NOTE`, `METRIC_SNAPSHOT`: Validates non-blank summary and sanitizes text before persistence.
