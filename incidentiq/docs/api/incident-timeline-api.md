# Incident Timeline & Comments API Reference

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}`

## Endpoints

- `GET /timeline?cursor=<cursor>&page=0&size=50` — Deterministic `(occurred_at ASC, id ASC)` chronological operational timeline (read-only; `VIEW_INCIDENTS`).
- `GET /comments?page=0&size=50` — Paginated comments & notes (`VIEW_INCIDENTS`).
- `POST /comments` — Append sanitized `COMMENT`, `INVESTIGATION_NOTE`, `MITIGATION_NOTE`, or `RESOLUTION_NOTE` (`MANAGE_INCIDENTS`).
- `PATCH /comments/{commentId}` — Edit comment content (author or `OWNER`/`MAINTAINER`; sets `edited=true`).
- `DELETE /comments/{commentId}` — Audited soft-redaction preserving authorship & audit record.
