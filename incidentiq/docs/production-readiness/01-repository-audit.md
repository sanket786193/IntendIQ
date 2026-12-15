# 01 — Repository Audit Baseline

- **Audit Date**: 2026-12-10
- **Audited Commit (`HEAD`)**: `f7035fcf9138a26fdc7178cf731432f26321a1b7`
- **Repository Root**: `c:\Second-Project\incidentiq` (`incidentiq/` Spring Boot + `incidentiq/frontend/` React SPA)
- **Host Tooling Observed**: Java `24.0.2` (Maven `--release 21`), Node `v22.16.0`, npm `11.4.1`, Docker Desktop daemon **OFFLINE** (`//./pipe/dockerDesktopLinuxEngine` unavailable), `k6` & `psql` not installed.

---

## Inventory Summary

- **Backend**: `1,045` main Java source files across 13 feature modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) + `security`, `reliability`, `monitoring`, `common`, `config`; `64` Java test files (including `11` `*IntegrationTest` + `1` `IncidentIqApplicationTests`).
- **Database**: `11` Flyway SQL migrations (`V1__init_auth_schema.sql` through `V11__phase11_performance_indexes.sql`).
- **Frontend**: React `18.3.1`, TypeScript `5.7.2`, Vite `6.0.5`, Vitest `2.1.8`, TanStack Query `5.62.0`, Tailwind CSS, 12 domain routes + `/onboarding` + `/` + `NotFoundPage`.
- **Infrastructure & Ops**: `Dockerfile`, `frontend/Dockerfile`, `compose.yml`, `compose.prod.yml`, `infra/nginx/{nginx,default,http-only}.conf`, `infra/prometheus/`, `infra/grafana/` (`12` dashboards), `.github/workflows/{ci,release}.yml`, `scripts/{backup,deployment,demo}/*.sh` (`13` bash scripts).

## Build & Config Reality Checks

- **Hybrid Persistence Confirmed**: `pom.xml` uses `spring-boot-starter-data-jpa` (`ddl-auto: validate` in `prod`) for `auth`, `user`, `project`, `service`, and `audit` `@Entity` models alongside `NamedParameterJdbcTemplate` for high-throughput `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, and `dashboard`.
- **Unused Starters Flagged**: `pom.xml` includes `spring-boot-starter-websocket`, `spring-boot-starter-security-oauth2-client`, and `spring-ai-starter-mcp-client` (`spring.ai.mcp.client.enabled: false` in `application.yml`) with zero runtime handlers.
- **Unrunnable Frontend Script**: `frontend/package.json` defines `"test:e2e": "playwright test"` without installing `@playwright/test` or creating `playwright.config.ts`.
- **No Leaked Credentials**: `Test-Path incidentiq\.env == False`; `.env.example` contains placeholders only; fail-fast `ProductionConfigurationValidator`, `AesSecretCipherAdapter`, and `SecureServiceCredentialCryptoAdapter` reject missing/dev secrets in `prod`.
