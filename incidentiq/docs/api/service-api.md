# Service Management APIs (Phase 03)

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/projects/{projectId}/services` | `OWNER`, `MAINTAINER` | Registers service in `DEVELOPMENT`, `STAGING`, or `PRODUCTION` (`201 Created` + `Location`) |
| `GET` | `/api/v1/projects/{projectId}/services` | Project member | DB-paginated, filterable by `environment`, `status`, `search`, sorted by `createdAt`, `updatedAt`, `name`, `environment` |
| `GET` | `/api/v1/projects/{projectId}/services/{serviceId}` | Project member | Enforces `service.projectId == projectId` (`404` otherwise) |
| `PATCH` | `/api/v1/projects/{projectId}/services/{serviceId}` | `OWNER`, `MAINTAINER` | Updates metadata (`name`, `description`, `technologyStack`, `serviceVersion`) |
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/disable` | `OWNER`, `MAINTAINER` | `ACTIVE -> DISABLED` (blocks future ingestion auth) |
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/enable` | `OWNER`, `MAINTAINER` | `DISABLED -> ACTIVE` |
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/archive` | `OWNER`, `MAINTAINER` | Transitions to `ARCHIVED` (terminal for modifications) |

## Example Request (`POST /api/v1/projects/{projectId}/services`)

```json
{
  "name": "Payment Service",
  "description": "Handles payment transactions",
  "environment": "PRODUCTION",
  "technologyStack": "Java 21, Spring Boot",
  "serviceVersion": "1.0.0"
}
```
