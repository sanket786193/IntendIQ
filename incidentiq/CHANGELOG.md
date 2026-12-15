# Changelog

## [1.0.0-rc1] — 2026-12-15 (Phase F5: Public Product Landing Page, Interactive Demo, Docs Portal & Release Candidate)
### Product & Public Experience
- **Landing Page (`/`)**: Added `LandingPage.tsx`, `PublicShell.tsx`, vector `BrandMark`, SEO metadata (`index.html`, `robots.txt`, `sitemap.xml`), Open Graph preview SVG (`og-preview.svg`), favicon (`favicon.svg`), interactive real-screenshot gallery (`overview.png`, `incident.png`, `mobile-logs.png`), and accessible `<dialog>` lightbox.
- **Developer Documentation Portal (`/docs/*`)**: Added searchable topic portal (`getting-started`, `authentication`, `log-ingestion`, `detection-rules`, `incidents`, `ai-investigations`, `knowledge-base`, `api`, `architecture`) with copyable Java/Spring Boot, Go, Python, Node.js, and cURL single/batch ingestion examples + dismissible contextual `<FeatureDiscoveryBanner />` pointers.
- **Isolated Interactive Demo Sandbox (`/demo` & `com.incidentiq.demo`)**: Added dual-mode Commerce Platform showcase (`Connected Backend Demo API` when `incidentiq.demo.enabled=true` + `Deterministic Browser Sandbox` offline fallback) with session token isolation, 4 failure scenarios (`DB_EXHAUSTION`, `PAYMENT_HTTP_500`, `REDIS_UNAVAILABILITY`, `CRITICAL_FATAL_FAILURE`), rate/AI quotas, 11-step skip/resume walkthrough, and deterministic grounded RCA citations.

### Cross-Stack Bug Fixes & Release Hardening
- Fixed `SecurityConfig` ingestion chain (`@Order(1)`) CORS preflight support (`HttpMethod.OPTIONS` + `X-IncidentIQ-API-Key` allowed header) and configured `spring.servlet.multipart` `10MB` / `12MB` bounds with `413 Payload Too Large` exception handling.
- Fixed RFC 9457 `errors` field extraction in `apiClient.ts`, `IngestLogResponse` TS return typing, `LogExplorerPage` URL parameter sync (`correlationId`, `keyword`, safe dates), and delivery retry error reporting.
- Fixed batch ingestion payload field (`"events"` -> `"logs"` with `"batchId"`) and HTTP status assertions in `scripts/demo/*.sh` and `performance/k6/*.js`.
- Updated `Dockerfile` JAR copy pattern (`incidentiq-*.jar`) and bumped version metadata to `1.0.0-rc1` (`pom.xml` / `1.0.0-rc.1` `package.json`).

## [1.0.0-phase12] — 2026-12-08 (Phase 12: Audit, Hardening, Deployment & Portfolio Readiness)
### Security & Reliability Fixes
- **Production Fail-Fast Validation**: Added `ProductionConfigurationValidator` (`prod` profile) and removed silent development cipher/unsalted-hash fallbacks in `AesSecretCipherAdapter` and `SecureServiceCredentialCryptoAdapter`.
- **Transactional Lease Recovery**: Fixed `InvestigationExecutionService.recoverExpiredLeases()` and `IndexingExecutionService.recoverExpiredLeases()` to run inside `TransactionTemplate`.
- **Filter Route Alignment**: Fixed `ApiRateLimitAndBackpressureFilter` route classification for `/analyses`, `/analyses/jobs/*/retry`, and `/events/stream`.
- **SQL Hardening**: Escaped LIKE wildcard characters (`%`, `_`, `\`) in `JdbcIncidentRepositoryAdapter` keyword search.
- **Edge Security & Upload Limits**: Hardened `frontend/nginx.conf` and added `infra/nginx/` configs (security headers, 15 MiB upload cap, SSE unbuffered proxy, `/actuator/prometheus` external block).

### Frontend Fixes
- Fixed `ServiceCredential` (`credentialId`, `maskedKey`) and `AnalysisEvidence` (`evidenceId`, `type`, `summary`) DTO contract mismatches.
- Fixed `detectionApi.simulateRule` (`startTime`, `endTime`, `maximumEvents`) and `incidentApi.resolve` (`rootCauseStatus`) request contracts.
- Wired project member role update and removal actions in `ProjectSettingsPage`, added `NotFoundPage` 404 route, and split vendor bundle chunks in `vite.config.ts`.

### Build, CI/CD, Deployment & Documentation
- Configured `maven-surefire-plugin`, `maven-failsafe-plugin`, `jacoco-maven-plugin` (`0.8.13`), and `springdoc-openapi-starter-webmvc-ui` (`3.1.0`) in `pom.xml`.
- Added root `.github/workflows/ci.yml` and `.github/workflows/release.yml`.
- Added `compose.prod.yml`, `scripts/backup/*`, `scripts/deployment/*`, `scripts/demo/*`, `docs/api/openapi.json`, `docs/api/postman/*`, 24 architecture diagrams, audit reports, and portfolio materials.
