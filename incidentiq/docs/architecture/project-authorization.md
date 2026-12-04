# Project Authorization & Multi-Tenant Isolation (Phase 03)

## 1. Project RBAC Matrix

| Permission | OWNER | MAINTAINER | RESPONDER | VIEWER |
|---|---|---|---|---|
| View project | Yes | Yes | Yes | Yes |
| Update project | Yes | Yes | No | No |
| Archive project | Yes | No | No | No |
| Restore project | Yes | No | No | No |
| Manage members | Yes | No | No | No |
| Transfer ownership | Yes | No | No | No |
| View services | Yes | Yes | Yes | Yes |
| Register service | Yes | Yes | No | No |
| Update service | Yes | Yes | No | No |
| Archive service | Yes | Yes | No | No |
| Manage service credentials | Yes | Yes | No | No |
| View incidents (planned) | Yes | Yes | Yes | Yes |
| Manage incidents (planned) | Yes | Yes | Yes | No |

---

## 2. Centralized Authorization Flow

```mermaid
flowchart TD
    Req["Authenticated Request (JWT sub = actingUserId)"] --> AuthZ["ProjectAuthorizationService.requireAccess(projectId, userId, permission)"]
    AuthZ --> Exists{"Project exists & user is member?"}
    Exists -->|"No"| NotFound["404 Not Found (Conceal inaccessible project ID)"]
    Exists -->|"Yes"| Allowed{"Member role permits action?"}
    Allowed -->|"No"| Denied["Audit PROJECT_ACCESS_DENIED (REQUIRES_NEW) -> 403 Forbidden"]
    Allowed -->|"Yes"| Proceed["Return ProjectAccessContext(projectId, status, role)"]
```

---

## 3. Isolation & Security Policy

- **No JWT Permission Caching**: Dynamic project roles are always verified against authoritative `project_members` rows in PostgreSQL, never stored in JWT claims.
- **404 vs 403 Concealment Policy**: Non-members and missing projects both receive `404 Not Found` to prevent project/service UUID enumeration (IDOR); verified members lacking the required permission receive `403 Forbidden`.
- **Global `ADMIN` Separation**: Global `ADMIN` users do **not** silently bypass project membership requirements.
- **Cross-Project Isolation**: Service and credential queries always scope by `(service_id, project_id)` and `(credential_id, service_id)`, returning `404` on cross-project ID mismatches.
