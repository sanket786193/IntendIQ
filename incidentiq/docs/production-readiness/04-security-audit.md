# 04 — Security & Multi-Tenant Audit

- **Audit Date**: 2026-12-10
- **Reference Evidence**: [06-security-audit.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/final-audit/06-security-audit.md), [ai-security-verification.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/security/ai-security-verification.md), [npm-audit-report.json](file:///c:/Second-Project/incidentiq/incidentiq/docs/security/npm-audit-report.json)

---

## Verified Backend & AI Security Posture

- **Authentication**: Argon2id default password hashing (`DelegatingPasswordEncoder`), constant-time unknown user login defense, `RS256` JWT validation (`iss`, `aud`, `exp`), `FOR UPDATE` refresh token rotation with token-family reuse revocation, and full-user token revocation on password change.
- **Authorization & Multi-Tenancy**: `ProjectAuthorizationService` enforces fail-closed project membership + RBAC (`404` concealment for non-members/missing projects, `403` + `PROJECT_ACCESS_DENIED` audit for insufficient roles; global `ADMIN` does not silently bypass membership). All project-scoped SQL queries and Redis keys partition by `projectId`.
- **Production Secrets Enforcement**: `ProductionConfigurationValidator`, `AesSecretCipherAdapter` (AES-256-GCM), and `SecureServiceCredentialCryptoAdapter` (HMAC-SHA256 for `X-IncidentIQ-API-Key`) abort `prod` startup if required secrets (`>= 32` chars), JWT keys, Redis password, non-wildcard CORS, or `allow-private-targets=false` checks fail.
- **Injection & SSRF Controls**:
  - Parameterized SQL everywhere; wildcard escaping fixed in `JdbcIncidentRepositoryAdapter` and `JdbcKnowledgeRepositoryAdapter` (`DEF-P13-001`, verified via `RagKeywordEscapingTest`).
  - `WebhookUrlValidator` rejects loopback, private RFC1918, and cloud metadata IPs (`169.254/16`), with redirects disabled (`Redirect.NEVER`).
  - `SafeDocumentParserAdapter` hardens XML (`disallow-doctype-decl=true`, external entities off), bounds DOCX ZIP entries, and rejects macros/traversal.
  - AI prompts strip secrets (`ContextSanitizer`), fence untrusted logs/RAG, bind `projectId`/`incidentId` server-side in read-only capped `IncidentInvestigationTools`, and reject fabricated evidence IDs (`AiResponseValidator`).
- **Frontend Project-Switch State Hygiene**: Added `useEffect` resets on `activeProjectId` change in `LogExplorerPage.tsx`, `DetectionRulesPage.tsx`, and `ServicesAndCredentialsPage.tsx` so selected IDs or one-time issued keys do not linger across tenant switches.

## Remaining Security Gaps

1. **`DEF-P13-006` (`P1`, Runtime `zod < 4.6.6` High Advisory)**: `npm audit` reports `2` critical (`tinypool` dev-only), `2` high (`zod < 4.6.6` runtime + dev transitive), and `3` moderate advisories. `.github/workflows/ci.yml` fails runtime builds only on `--audit-level=critical`.
2. **Stateless JWT Window After Disable (`DEF-P13-008`, `P2`)**: Disabled users cannot log in/refresh/change password, while existing `15m` access tokens remain valid until expiration; `AdminUserController` exposes read-only listing only.
3. **Live Two-Tenant DB Isolation (`BLOCKED`)**: End-to-end PostgreSQL/pgvector/Kafka/Redis two-project integration tests require running Docker Engine.
