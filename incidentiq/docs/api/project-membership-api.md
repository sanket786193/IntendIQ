# Project Membership APIs (Phase 03)

| Method | Path | Access | Notes |
|---|---|---|---|
| `GET` | `/api/v1/projects/{projectId}/members` | Project member | Returns minimal member profiles (`userId`, `firstName`, `lastName`, `email`, `role`, timestamps) |
| `POST` | `/api/v1/projects/{projectId}/members` | `OWNER` | Adds existing `ACTIVE` user by normalized `email` (`201 Created`) |
| `PATCH` | `/api/v1/projects/{projectId}/members/{userId}` | `OWNER` | Updates member role; blocks demoting final `OWNER` (`409`) |
| `DELETE` | `/api/v1/projects/{projectId}/members/{userId}` | `OWNER` | Removes member (`204 No Content`); blocks removing final `OWNER` (`409`) |
| `POST` | `/api/v1/projects/{projectId}/transfer-ownership` | `OWNER` | Atomically promotes existing active member to `OWNER` and demotes acting owner to `MAINTAINER` (`204 No Content`) |

## Example Requests

**Add Member (`POST /api/v1/projects/{projectId}/members`)**
```json
{
  "email": "developer@example.com",
  "role": "MAINTAINER"
}
```

**Transfer Ownership (`POST /api/v1/projects/{projectId}/transfer-ownership`)**
```json
{
  "newOwnerUserId": "5a8b7c6d-1234-4abc-9def-0123456789ab"
}
```
