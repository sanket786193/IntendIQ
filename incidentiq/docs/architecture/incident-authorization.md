# Incident Authorization & RBAC Policy

## Project-Scoped Access Control

All REST operations under `/api/v1/projects/{projectId}/incidents/**` require a human RS256 Bearer JWT (`ServiceApiKeyAuthenticationFilter` tokens are rejected with `401 Unauthorized`).

### Role Matrix

| Operation | `OWNER` | `MAINTAINER` | `RESPONDER` | `VIEWER` |
|---|---|---|---|---|
| View incidents, timeline, evidence, stats | Yes | Yes | Yes | Yes |
| Create manual incident | Yes | Yes | Yes | No |
| Acknowledge / Investigate / Mitigate / Resolve / Reopen | Yes | Yes | Yes | No |
| Self-assign (`/assign` with own user ID) | Yes | Yes | Yes | No |
| Assign or unassign other members | Yes | Yes | No | No |
| Add/edit/redact own comments & attach evidence | Yes | Yes | Yes | No |
| Manage postmortem & link incidents | Yes | Yes | Yes | No |
| Merge incidents (`/merge`) | Yes | Yes | No | No |

### Operational Policies

- **Unassigned Incidents**: `OWNER`, `MAINTAINER`, and `RESPONDER` members may act on unassigned incidents (e.g. acknowledge, investigate, resolve) within their active project.
- **Assignee Eligibility**: Only active (`UserStatus.ACTIVE`) members of the same `projectId` holding a non-`VIEWER` role (`OWNER`, `MAINTAINER`, `RESPONDER`) may be assigned.
- **Cross-Project Concealment & IDOR Protection**: Non-members receive `404 Not Found` from `ProjectAccessPort.requireAccess`; verified `VIEWER`s attempting mutations receive `403 Forbidden` with an independent `PROJECT_ACCESS_DENIED` audit log entry.
- **Archived Projects**: All mutating operations return `409 Conflict` (`ProjectArchivedException`); read queries remain permitted.
