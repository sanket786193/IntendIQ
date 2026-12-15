# IncidentIQ Final Application Security Audit

- **Audit Date**: 2026-12-08
- **Standards Alignment**: OWASP Top 10 (2021) & OWASP API Security Top 10 (2023)
- **Important Disclaimer**: Static code inspection and automated dependency/slice tests reduce risk but do not replace dynamic penetration testing against a live running environment.

---

## 1. OWASP & Architecture Security Controls Review

| Control Area | Verification Evidence | Status |
|---|---|---|
| **Broken Access Control / IDOR** | Every project-scoped endpoint extracts `UUID.fromString(jwt.getSubject())` from the verified RS256 JWT (never trusting client-supplied user IDs) and calls `ProjectAuthorizationService.requireAccess(projectId, userId, ProjectPermission.*)`. SQL queries filter `WHERE project_id = :projectId`. | `VERIFIED_VIA_CODE_AND_SLICE_TESTS` |
| **Authentication & Token Isolation** | Dual isolated `SecurityFilterChain`s (`@Order(1)` `/api/v1/logs/ingest/**` requires `X-IncidentIQ-API-Key` -> `ROLE_INGESTION_SERVICE`; `@Order(2)` requires RS256 Bearer JWT). `JwtConfig` validates `iss`, `aud`, `exp`, and RS256 signature. Refresh tokens use atomic `FOR UPDATE` rotation with reuse-triggered family revocation (`RefreshTokenService`). | `VERIFIED_VIA_CODE_AND_SLICE_TESTS` |
| **SQL Injection** | All JPA and JDBC (`JdbcTemplate` / `NamedParameterJdbcTemplate`) queries use bound parameters. Dynamic `ORDER BY` in `JdbcIncidentRepositoryAdapter` uses a strict `ALLOWED_SORT_COLUMNS` allowlist; LIKE filters in `JdbcLogSearchAdapter` and `JdbcIncidentRepositoryAdapter` (hardened in Phase 12) escape `\`, `%`, and `_`. | `VERIFIED_VIA_CODE` |
| **Stored / Reflected XSS** | React JSX auto-escapes rendered values; backend `NotificationContentSanitizer` HTML-escapes email templates and strips CR/LF headers; `SecurityConfig` sets `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, and strict CSP; Nginx sets matching edge headers. | `VERIFIED_VIA_CODE_AND_UNIT_TESTS` |
| **CSRF & CORS** | Stateless Bearer/API-Key API (`SessionCreationPolicy.STATELESS`, `allowCredentials=false`); explicit `CORS_ALLOWED_ORIGIN` allowlist; `ProductionConfigurationValidator` rejects wildcard `*` CORS in `prod`. | `VERIFIED_VIA_CODE_AND_UNIT_TESTS` |
| **SSRF (Webhooks & Slack)** | `WebhookUrlValidator` enforces HTTPS in production, rejects embedded `user:pass@`, blocks `localhost`, `.local`, `.internal`, RFC-1918, loopback, link-local (`169.254.169.254`), CGNAT (`100.64.0.0/10`), and IPv6 ULA (`fc00::/7`), resolves DNS before connecting, and HTTP clients set `Redirect.NEVER`. | `VERIFIED_VIA_CODE_AND_UNIT_TESTS` |
| **Insecure Deserialization** | Jackson 3 `ObjectMapper` uses explicit parametric types (`JacksonEventEnvelopeCodec`) with zero `@class` / `enableDefaultTyping`. | `VERIFIED_VIA_CODE_AND_UNIT_TESTS` |
| **Secret Storage & Config Hardening** | Service API keys hashed with HMAC-SHA-256; webhook URLs & signing secrets encrypted at rest via AES-256-GCM (`AesSecretCipherAdapter`); passwords hashed with Argon2id; logs/responses mask secrets. **Phase 12 P0 Fix**: removed silent production fallback to dev cipher/unsalted SHA-256 via `ProductionConfigurationValidator` + profile checks in `AesSecretCipherAdapter` & `SecureServiceCredentialCryptoAdapter`. | `VERIFIED_VIA_CODE_AND_UNIT_TESTS` |
| **Rate Limiting & Backpressure** | `InMemoryAuthRateLimiter` protects auth endpoints; `ServiceCredentialAttemptLimiter` throttles invalid API keys; `ApiRateLimitAndBackpressureFilter` + `RedisTokenBucketRateLimiter` protect management, AI, RAG, simulation, and SSE routes. **Phase 12 P1 Fix**: fixed URI matching for `/analyses` and `/events/stream`. | `VERIFIED_VIA_CODE_AND_SLICE_TESTS` |
| **Observability / Admin Exposure** | `/api/v1/admin/**` restricted to `ROLE_ADMIN`; `/actuator/prometheus` and `/actuator/metrics/**` default to `ROLE_ADMIN` and return `403` through Nginx reverse proxy; OpenAPI/Swagger disabled in `application-prod.yml` and blocked at Nginx. | `VERIFIED_VIA_CODE_AND_SLICE_TESTS` |

---

## 2. Dependency & Secret Scanning Results

### Frontend (`npm audit`)
Executed `npm audit --json` on `incidentiq/frontend` (`2026-12-08`):
- **Report Artifact**: `docs/security/npm-audit-report.json`
- **Summary**: `7` advisories (`3` moderate, `2` high, `2` critical):
  - **Runtime (`dependencies`)**:
    - `zod < 4.6.6` (**High**, `GHSA-mrhx-c7xc-m3w5` — memory exhaustion on oversized collections). *Risk Assessment & Decision*: Used only for bounded client-side login/register form validation (`max` short strings, browser-local); upgrading `zod` v3 -> v4 is a major breaking change across `@hookform/resolvers`. Tracked as accepted/deferred P1 upgrade for next minor release.
  - **Dev/Test Only (`devDependencies`)**:
    - `tinypool <= 2.1.1` (**Critical**, `GHSA-5gmw-xhrv-c9v3`, `GHSA-85c8-ppgw-ccpr`), `vitest <= 4.1.10`, `@vitest/mocker <= 4.1.11`, `vite <= 6.4.3`, `esbuild <= 0.24.2` (**Moderate**). *Risk Assessment*: Not bundled into `dist/` or `nginx` production container (`npm run build` outputs static assets only). Upgrade requires `vitest` major bump (`vitest@5.x`).

### Backend & Container Scanning
- **CI Integration**: `.github/workflows/ci.yml` configures `aquasecurity/trivy-action@0.29.0` (filesystem scan) and `gitleaks/gitleaks-action@v2` (git secret scan), and `.github/workflows/release.yml` scans built backend and frontend Docker images and generates CycloneDX SBOMs (`anchore/sbom-action@v0.18.0`).
- **Local Scan Status**: Local `trivy` and `gitleaks` CLI binaries and Docker daemon are not installed/running locally, so container image scans could not run locally (`BLOCKED` — verified in GitHub Actions upon push).
- **Manual Secret Scan**: Audited all tracked/staged files and `.env.example`; zero real API keys, private keys, or production passwords exist in repository or Git history.

---

## 3. Multi-Tenant Project Isolation Verification

Project isolation (`Project A` vs `Project B`) is enforced and tested across:
- **Unit & Security Slice Tests**: `ProjectAndServiceWebSecurityTest`, `IngestionWebSecuritySliceTest`, `DetectionWebSecuritySliceTest`, `IncidentWebSecuritySliceTest`, `AnalysisWebSecuritySliceTest`, `RagWebSecuritySliceTest`, `NotificationAndDashboardWebSecuritySliceTest`, `DashboardAggregationServiceTest`, `ReliabilityCacheAndRateLimitTest` (`CacheKeyBuilder` project-scoped keys).
- **PostgreSQL / pgvector / Redis Integration Suites** (`*IntegrationTest`): Implemented in source (`IncidentLifecyclePostgresKafkaIntegrationTest`, `AiAnalysisPostgresKafkaIntegrationTest`, `RagPgvectorKafkaIntegrationTest`, `NotificationDashboardSsePostgresKafkaIntegrationTest`, `ReliabilityRedisPostgresKafkaIntegrationTest`), currently `IMPLEMENTED_UNVERIFIED` locally until Docker Desktop is started.
