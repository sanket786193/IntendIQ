# Phase 13 — Build & Deployment Verification Audit

- **Audit Date**: 2026-12-10
- **Host Limitations**: Docker Desktop (`//./pipe/dockerDesktopLinuxEngine`) offline; no cloud credentials configured or provisioned.

---

## Verification Matrix

| Artifact / Stage | Verification Method Used | Outcome | Notes / Blockers |
|---|---|---|---|
| **Maven Build, Surefire & JaCoCo** | `.\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"` (`JAVA_HOME=C:\Program Files\Java\jdk-24`) | **PASS** | Compiles `1,045` main & `63` test classes (`--release 21`), packages `incidentiq-0.0.1-SNAPSHOT.jar`, runs Surefire + JaCoCo. Integration tests skipped via `-DskipITs` due to offline Docker. |
| **Unused Maven Starters (`DEF-P13-007`)** | Inspection of `pom.xml` + `src/main/java` + `application.yml` | **FINDING (P2)** | `spring-boot-starter-websocket`, `spring-boot-starter-security-oauth2-client`, and `spring-ai-starter-mcp-client` (`enabled: false`) are present in `pom.xml` with zero runtime handlers. |
| **Frontend `lint`, `test`, `build`** | `npm run lint && npm test && npm run build` | **PASS** | `tsc --noEmit`, Vitest (`src/test/app.test.tsx`), Vite production bundle (`dist/`). |
| **Frontend `test:e2e`** | Inspection of `package.json` | **BROKEN (`DEF-P13-005`)** | `"test:e2e": "playwright test"` lacks `@playwright/test` dependency & `playwright.config.ts`. |
| **Compose Config Interpolation** | `docker compose -f compose.yml --env-file .env.example config --quiet` & `compose.prod.yml` | **PASS** | Both exited `0` (verified YAML syntax, networks, healthchecks, profiles, internal ports). |
| **Docker Image Builds & Stack Boot** | `Dockerfile`, `frontend/Dockerfile`, `compose.prod.yml` inspection; `docker info` | **BLOCKED** | Image builds & container healthcheck execution require live Docker daemon. |
| **Nginx Reverse Proxy & TLS/SSE** | Inspection of `infra/nginx/default.conf`, `http-only.conf` | **STATIC PASS / LIVE BLOCKED** | `proxy_buffering off`, `proxy_read_timeout 3600s`, security headers, `/actuator` + `/v3/api-docs` external `403` confirmed in config; live Certbot TLS & proxy routing require public domain + Docker host. |
| **Backup, Deployment & Demo Scripts** | Git Bash syntax check (`bash -n` on all 13 `*.sh` scripts in `scripts/{backup,deployment,demo}/`) | **SYNTAX PASS / LIVE BLOCKED** | All 13 scripts exited `0` on `bash -n`; live `pg_dump`/restore & demo execution require running Docker PostgreSQL + backend. |
| **GitHub Actions CI/CD** | Inspection of `.github/workflows/ci.yml` & `release.yml` | **CONFIG VERIFIED / UNEXECUTED HERE** | Least-privilege permissions, timeouts, Testcontainers CI, Trivy + Syft SBOM, environment gate; awaiting remote GitHub runner execution. Corrected Diagram 22 doc drift (`ci.yml` uses Testcontainers via `./mvnw clean verify -B`, not GHA `services:`). |
| **Public Cloud Deployment** | `docs/deployment/cloud-deployment-guide.md` | **NOT_IMPLEMENTED** | Intentionally not provisioned (no paid infrastructure without authorization). |
