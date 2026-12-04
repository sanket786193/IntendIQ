# Detection Rule Management APIs

Authenticated via human Bearer JWT (`Authorization: Bearer <token>`). Machine service API keys are rejected (`401`).

| Method | Endpoint | Permission | Description |
|---|---|---|---|
| `POST` | `/api/v1/projects/{projectId}/detection-rules` | `OWNER`, `MAINTAINER` | Create a project- or service-scoped detection rule (`201 Created`) |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/defaults` | `OWNER`, `MAINTAINER` | Idempotently initialize default detection rules |
| `GET` | `/api/v1/projects/{projectId}/detection-rules` | Project member | List paginated rules (`type`, `status`, `page`, `size`) |
| `GET` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}` | Project member | Fetch single rule configuration & current revision |
| `PATCH` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}` | `OWNER`, `MAINTAINER` | Update rule thresholds/conditions & increment `revision` |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}/enable` | `OWNER`, `MAINTAINER` | Enable rule |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}/disable` | `OWNER`, `MAINTAINER` | Disable rule |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}/archive` | `OWNER`, `MAINTAINER` | Archive rule permanently |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}/suppress` | `OWNER`, `MAINTAINER` | Set or clear `suppressedUntil` timestamp |
| `POST` | `/api/v1/projects/{projectId}/detection-rules/{ruleId}/simulate` | `OWNER`, `MAINTAINER` | Run isolated historical rule simulation |
