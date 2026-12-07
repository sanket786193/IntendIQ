# Incident Postmortem & Resolutions API Reference

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}`

## Endpoints

- `GET /resolutions` — Lists all historical resolution records in reverse chronological order (preserved across reopenings; `VIEW_INCIDENTS`).
- `GET /postmortem` — Retrieves the structured incident postmortem (`DRAFT` or `FINALIZED`; `VIEW_INCIDENTS`) enriched with `incidentReference`, `incidentStartedAt`, `incidentEndedAt`, and the factual `timeline` entries from `incident_timeline`.
- `PUT /postmortem` — Creates or updates the incident postmortem (`MANAGE_INCIDENTS`, supports `expectedVersion`) and returns the enriched postmortem with factual `timeline`. Once `FINALIZED`, downgrading back to `DRAFT` is rejected. Note: LLM-assisted drafting is intentionally out of scope in Phase 07.
