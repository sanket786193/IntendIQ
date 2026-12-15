# Phase 13 — Independent Application Security Audit

- **Audit Date**: 2026-12-10
- **Methodology**: OWASP-aligned source review across auth, authorization, persistence SQL, file parsing, SSRF, XSS/CSRF/CORS, AI prompt/tool boundaries, and frontend dependency scanning (`npm audit`). Live penetration/multi-tenant integration tests against running containers are `BLOCKED` by offline Docker Desktop.

---

## 1. Security Controls Verified in Code & Slice Tests

| Control Area | Finding / Evidence | Status |
|---|---|---|
| **Broken Access Control & Multi-Tenant IDOR** | `ProjectAuthorizationService` verifies project + membership + `ProjectPermission` on all `/api/v1/projects/{projectId}/**` flows; returns `404` for non-members/missing projects (concealment), `403` + `PROJECT_ACCESS_DENIED` audit for insufficient roles; global `ADMIN` does not silently bypass membership. Cross-entity lookups (`incidents`, `analyses`, `jobs`, `candidates`, `documents`, `deliveries`, `integrations`) all require matching `projectId`. | `VERIFIED (Unit/Slice)` / `BLOCKED (Live DB IT)` |
| **Authentication & Token Security** | Argon2id password hashing (`DelegatingPasswordEncoder` default), constant-time dummy hash check on missing users (`LoginService`), RS256 JWT `iss`/`aud`/`exp` validation (`JwtConfig`), refresh rotation + `FOR UPDATE` reuse family revocation (`RefreshTokenService`), `no-store` headers on token responses. | `VERIFIED (Unit/Slice)` |
| **Ingestion Machine Auth** | Dedicated `@Order(1)` `SecurityFilterChain` for `/api/v1/logs/**` via `X-IncidentIQ-API-Key`; `SecureServiceCredentialCryptoAdapter` uses keyed HMAC-SHA256 + constant-time verification and fails fast in `prod` if secret `< 32` chars; key attempts rate-limited. | `VERIFIED (Unit)` |
| **SQL Injection & Wildcard Abuse** | All SQL adapters use parameterized `NamedParameterJdbcTemplate`/`JdbcTemplate` or JPA `Specification`s (`ServicePersistenceAdapter`). Fixed Phase 13 **`DEF-P13-001`**: added `escapeLike()` + `ESCAPE '\'` to `JdbcKnowledgeRepositoryAdapter.keywordSearch()`. | `VERIFIED_FIXED (Unit)` |
| **SSRF & Secret Storage** | `WebhookUrlValidator` resolves target IPs, blocks loopback/RFC1918/link-local/metadata addresses when `allow-private-targets=false` (enforced by `ProductionConfigurationValidator` in `prod`), and HTTP clients disable redirects (`Redirect.NEVER`). Integration secrets & webhook URLs encrypted via AES-256-GCM (`AesSecretCipherAdapter`, fail-fast in `prod`). | `VERIFIED (Unit)` |
| **Document Parsing & XXE / Zip Bomb** | `SafeDocumentParserAdapter` configures XML `FEATURE_SECURE_PROCESSING`, `disallow-doctype-decl=true`, disables external entities/DTD/XInclude, caps DOCX ZIP entries (`MAX_ZIP_ENTRIES`), blocks `..` path traversal and `vbaProject*.bin` macros, and bounds FlateDecode PDF expansion. | `VERIFIED (Source + Unit)` |
| **XSS, CSRF, CORS, Headers** | Stateless Bearer API disables CSRF safely; `SecurityConfig` sets `X-Content-Type-Options`, `X-Frame-Options: DENY`, `ReferrerPolicy: NO_REFERRER`, CSP (`default-src 'none'; frame-ancestors 'none'` in `prod`); Nginx `default.conf` adds HSTS + CSP + `/actuator` `403`; React JSX renders text safely with zero `dangerouslySetInnerHTML`/`eval`. | `VERIFIED (Config/Source)` |
| **AI Prompt & Tool Safety** | `ContextSanitizer` strips secrets and bounds length; prompts fence logs/RAG as untrusted data; `IncidentInvestigationTools` injects server-bound `projectId`/`incidentId`, permits read-only lookups only, and halts beyond `maxCalls`; 9-stage `AiResponseValidator` rejects fabricated citations. | `VERIFIED (Unit)` |
| **Secret Exposure** | Zero committed `.env` (`Test-Path incidentiq\.env == False`); `.env.example` holds placeholders cleanly; `ResourceAuditService` strips `password`, `token`, `apiKey`, `secret`, `authorization`. | `VERIFIED` |

---

## 2. Security Limitations & Open Advisories

1. **Frontend Runtime `zod` High Advisory (`DEF-P13-006`, Severity: High)**:
   - `incidentiq/docs/security/npm-audit-report.json` (`npm audit`) reports 7 advisories in `frontend/node_modules`: 2 critical (`tinypool` dev-only Vitest dependency), 2 high (including runtime `zod < 4.6.6` stack-overflow / DoS risk), and 3 moderate (`vite`/`esbuild` dev-only). Note `.github/workflows/ci.yml` only fails runtime builds on `--audit-level=critical`, leaving `zod` unblocked unless tightened.
2. **Stateless JWT Window After User Disable (`DEF-P13-008`, Severity: Low / P2)**:
   - Disabled users cannot log in, refresh tokens, change passwords, be invited, or receive notifications, but unexpired JWTs (`15m` default) remain accepted until expiration; `AdminUserController` exposes read-only `GET /admin/users` only.
3. **Unauthenticated OpenAPI Toggle in Dev**:
   - Explicitly gated behind `springdoc.api-docs.enabled` (`false` in `prod`, `ProductionConfigurationValidator` + Nginx `default.conf` block `/v3/api-docs` and `/swagger-ui` with `403`).
4. **Live Multi-Tenant DB Penetration Tests**:
   - Full two-tenant PostgreSQL/pgvector/Kafka/Redis end-to-end isolation test suites (`*IntegrationTest`) remain `BLOCKED` locally pending Docker Engine.
