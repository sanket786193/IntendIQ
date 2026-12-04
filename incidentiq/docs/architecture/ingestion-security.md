# Ingestion Security Architecture

## 1. Strictly Isolated Security Filter Chains

`SecurityConfig` configures two ordered stateless `SecurityFilterChain` beans so human user credentials and machine ingestion credentials never cross:

| Order | Matcher | Auth Mechanism | Accepted Principal | Rejected Credentials |
|---|---|---|---|---|
| `@Order(1)` | `/api/v1/logs/ingest/**` | `ServiceApiKeyAuthenticationFilter` via `X-IncidentIQ-API-Key` | `ServicePrincipal` with `ROLE_INGESTION_SERVICE` | Human JWTs (`Authorization: Bearer`), missing/revoked/expired keys |
| `@Order(2)` | All other endpoints | Spring Security OAuth2 Resource Server RS256 JWT | `Jwt` principal (`USER`, `ADMIN`, `SERVICE`) | Machine `X-IncidentIQ-API-Key` headers |

## 2. Service Credential Lifecycle Enforcement

`ServiceApiKeyAuthenticationFilter` delegates raw key verification to `VerifyServiceCredentialUseCase` (`ServiceCredentialVerificationService`), which enforces in one atomic path:
- Prefix + constant-time SHA-256 hash match
- Credential status == `ACTIVE` and not expired
- Parent `MonitoredService` status == `ACTIVE` (disabled or archived services immediately lose ingestion access)
- Parent `Project` status == `ACTIVE` (archived projects immediately block ingestion)
- Throttled `last_used_at` timestamp updates in a separate short transaction (`REQUIRES_NEW`) when null or stale (`> 60s`)

## 3. Brute-Force Protection & Metrics

- Failed/missing API key checks increment `incidentiq.ingestion.authentication.failures`.
- `ServiceCredentialAttemptLimiter` enforces an expiring bounded per-IP window (`30` invalid attempts/minute) before database credential verification runs, returning HTTP `429 Too Many Requests` with `Retry-After`.
- Invalid credentials always return generic `401 Unauthorized` ProblemDetail responses without leaking prefix validity, service existence, or revocation reasons.

## 4. Human Query Authorization & Multi-Tenant Isolation

`LogQueryService` secures `GET /api/v1/projects/{projectId}/logs`, `/logs/{logId}`, and `/services/{serviceId}/logs`:
1. Requires human `Jwt` principal.
2. Enforces project membership via `ProjectAccessPort.requireAccess(projectId, userId, ProjectPermission.VIEW_SERVICES)`. Non-members receive concealed `404 Not Found` (preventing project enumeration).
3. Verifies `serviceDirectoryPort.existsInProject(projectId, serviceId)` whenever filtering by `serviceId` and SQL filters every query by `project_id = :projectId`.
4. Bounded keyword queries (`messageKeyword`) restrict scans to `<= 7` days to mitigate heavy wildcard query abuse.
