# Project & Service Management Test Plan (Phase 03)

| Suite | Type | Coverage |
|---|---|---|
| `ProjectDomainAndAuthorizationTest` | Unit | Slug generation, archive/restore invariants, RBAC permission matrix, 404 concealment vs 403 audit |
| `ProjectLifecycleAndMembershipServiceTest` | Unit | Atomic owner creation, duplicate slug rejection, duplicate member rejection, last-owner protection, atomic ownership transfer |
| `ServiceLifecycleAndCredentialTest` | Unit | Environment registration, duplicate service rejection, status transitions, credential generation/hashing, rotation, idempotent revocation, verification rejections (expired/revoked/disabled/archived) |
| `ProjectAndServiceWebSecurityTest` | `@WebMvcTest` | JWT authentication requirement, rejection of service API key on management routes, `201 Created` + `Location`, `Cache-Control: no-store`, RFC 9457 `ProblemDetail` mapping |
| `ArchitectureFitnessTest` | ArchUnit | Domain independence, application-to-infrastructure isolation, controller-to-persistence isolation, `project` <-> `service` one-way dependency, cycle freedom (`9/9` rules) |
| `ProjectAndServicePostgresIntegrationTest` | Testcontainers PostgreSQL | Flyway `V1`–`V3`, real JWT auth flow, RBAC matrix, cross-project IDOR isolation, **concurrent last-owner removal**, **concurrent credential rotation**, credential verification port, audit pagination |

## Run Commands

- Unit, `@WebMvcTest`, and ArchUnit (no Docker needed):
  ```bash
  ./mvnw test -Dtest='!*IntegrationTest,!*ApplicationTests'
  ```
- Full verification including PostgreSQL Testcontainers (requires running Docker daemon):
  ```bash
  ./mvnw verify
  ```
