# Full-Stack Application Security & Multi-Tenant Isolation Verification

- **Verification Date**: 2026-12-15 (Commit `480e536`)
- **Status**: `VERIFIED_CODE_AND_SLICE` (All WebSecurity `@WebMvcTest` slices + ArchUnit checks pass; live cross-container IDOR ITs blocked by offline Docker).

---

## 1. Security Control Audit Across Both Stacks

| Control Domain | Verified Implementation | Test / Verification Evidence |
|---|---|---|
| **RS256 JWT + Auth Rate Limiting** | Strict issuer (`incidentiq`), audience (`incidentiq-api`), expiration, Argon2id (`DelegatingPasswordEncoder`), constant-time login dummy hash, per-IP/email rate limits (`429`), and RS256 key fail-fast in `prod` (`ProductionConfigurationValidator`). | `JwtTokenAndAuthorizationTest`, `LoginServiceTest`, `RefreshTokenServiceTest`, `WebSecuritySliceTest`, `ProductionConfigurationValidatorTest` |
| **Security Filter Chain Separation & Ingestion CORS Fix (`DEF-INT-002`)** | `@Order(1)` strictly isolates `/api/v1/logs/ingest/**` for `X-IncidentIQ-API-Key` (`ServicePrincipal`, `INGESTION_SERVICE` role) and rejects human JWTs; `@Order(2)` restricts `/api/v1/admin/**` to `ROLE_ADMIN`. Added `.cors(...)` + `X-IncidentIQ-API-Key` allowed header so browser onboarding works for allowlisted origins while rejecting untrusted `Origin` preflights with `403`. | `IngestionWebSecuritySliceTest` (CORS regression test), `AdminReplayWebSecuritySliceTest`, `SecurityConfig.java` |
| **Project-Scoped RBAC & IDOR Defense** | Every project-scoped service/controller call validates membership and permission (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`) via `ProjectAccessPort`, returning `403`/`404` on cross-project UUIDs. SQL/JDBC queries constrain `project_id = :projectId`. | `ProjectAndServiceWebSecurityTest`, `IncidentWebSecuritySliceTest`, `AnalysisWebSecuritySliceTest`, `RagWebSecuritySliceTest`, `NotificationAndDashboardWebSecuritySliceTest`, `ui-workflows.test.tsx` |
| **XSS & Prompt Injection Mitigation** | React renders all log messages, stack traces, JSON attributes, comments, citations, and AI hypotheses as plain text without `dangerouslySetInnerHTML` (`workflows.test.tsx` asserts `<img src=x>` renders inert text). Backend `ContextSanitizer` redacts secrets/PII before prompts; `AiResponseValidator` rejects ungrounded evidence IDs. | `workflows.test.tsx`, `AnalysisDomainAndValidationTest`, `IncidentInvestigationToolsTest` |
| **SSRF & Secret Protection** | `WebhookUrlValidator` blocks non-HTTPS, credentials-in-URL, RFC-1918/loopback/metadata IPs, and DNS rebinding (`Redirect.NEVER`). Integration secrets & signing keys are AES-256-GCM encrypted at rest (`AesSecretCipherAdapter`). Nginx serves `X-Frame-Options: DENY`, `nosniff`, HSTS, strict CSP (`default-src 'self'`). | `NotificationDomainAndRoutingTest`, `infra/nginx/default.conf`, `frontend/nginx.conf` |
| **Upload Abuse & Dependency Audit** | Backend multipart limit aligned (`10MB` file / `12MB` request) with `413` `ProblemDetail` (`DEF-INT-004`). Known `npm audit` report stored in `docs/security/npm-audit-report.json` (`zod < 4.6.6` high advisory & dev-only `tinypool` noted — left untouched per strict no-unrequested dependency upgrade rule). | `RagWebSecuritySliceTest`, `docs/security/npm-audit-report.json` |
