# Project Management APIs (Phase 03)

All endpoints require Bearer RS256 JWT authentication.

## Endpoints

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/projects` | Authenticated (`ACTIVE` user) | Returns `201 Created` + `Location`; assigns creator `OWNER` |
| `GET` | `/api/v1/projects` | Authenticated | Paginated (`page`, `size <= 100`), filter `status`, `search`, controlled `sortBy` (`createdAt`, `updatedAt`, `name`) & `sortDirection` |
| `GET` | `/api/v1/projects/{projectId}` | Project member | Concealed `404` for non-members |
| `PATCH` | `/api/v1/projects/{projectId}` | `OWNER`, `MAINTAINER` | Rejects `ARCHIVED` projects (`409`) |
| `POST` | `/api/v1/projects/{projectId}/archive` | `OWNER` | Transitions `ACTIVE -> ARCHIVED` |
| `POST` | `/api/v1/projects/{projectId}/restore` | `OWNER` | Transitions `ARCHIVED -> ACTIVE` |
| `GET` | `/api/v1/projects/{projectId}/audit-logs` | Project member | Paginated sanitized project/service audit trail |

## Example Request (`POST /api/v1/projects`)

```json
{
  "name": "E-Commerce Platform",
  "description": "Production monitoring for e-commerce microservices"
}
```

## Example Response (`201 Created`)

```json
{
  "id": "d290f1ee-6c54-4b01-90e6-d701748f0851",
  "name": "E-Commerce Platform",
  "slug": "e-commerce-platform",
  "description": "Production monitoring for e-commerce microservices",
  "status": "ACTIVE",
  "currentUserRole": "OWNER",
  "createdAt": "2026-12-03T15:10:00Z",
  "updatedAt": "2026-12-03T15:10:00Z",
  "archivedAt": null
}
```
