# Detection History & Evidence APIs

Authenticated via human Bearer JWT (`VIEW_DETECTIONS` permission for project members).

- `GET /api/v1/projects/{projectId}/detections`
  - Optional filters: `serviceId`, `environment`, `severity`, `ruleId`, `state` (`ACTIVE`/`RECOVERED`), `fingerprint`, `startTime`, `endTime`, `page`, `size`.
- `GET /api/v1/projects/{projectId}/detections/{candidateId}`
  - Returns candidate episode summary, rule revision snapshot, observed value, threshold, occurrence count, and recovery details.
- `GET /api/v1/projects/{projectId}/detections/{candidateId}/evidence`
  - Returns bounded, sanitized evidence snapshots (`<= 20` default) retained independently of source log TTLs.
