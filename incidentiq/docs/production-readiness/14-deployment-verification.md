# 14 — Deployment, Docker, CI/CD & Backup Verification

- **Audit Date**: 2026-12-10
- **Environment Blocker**: Docker Desktop daemon (`dockerDesktopLinuxEngine`) offline; no paid cloud credentials provisioned.

---

## Verification Results

| Component | Verification Run | Result | Blocker / Remaining Gap |
|---|---|---|---|
| **Compose Schemas (`compose.yml`, `compose.prod.yml`)** | `docker compose --env-file .env.example config --quiet` | **PASS** (exit `0` for both) | Live container image builds & `compose up` blocked by offline Docker daemon. |
| **Dockerfiles (`Dockerfile`, `frontend/Dockerfile`)** | Multi-stage JDK 21 non-root user + healthcheck; Node 22 build + Nginx SPA inspected | **STATIC PASS / BUILD BLOCKED** | Runtime container build & startup require Docker Engine. |
| **Nginx Proxy & TLS/SSE (`infra/nginx/default.conf`, `http-only.conf`)** | Inspected `proxy_buffering off`, `proxy_read_timeout 3600s`, HSTS/CSP headers, `/actuator` & `/v3/api-docs` `403` blocks | **STATIC PASS / LIVE BLOCKED** | Live proxy & Certbot TLS require Docker host + domain. |
| **Production Profile & Fail-Fast Guard (`application-prod.yml`, `ProductionConfigurationValidator`)** | Verified `ProductionConfigurationValidatorTest` (`1/1`) rejects weak secrets, default Redis password, wildcard CORS, `allow-private-targets=true`, `ephemeral-test-keys=true` | **PASS** (Unit) / **BLOCKED** (Live Prod Compose) | Full live prod boot awaits Docker host. |
| **CI/CD Workflows (`.github/workflows/ci.yml`, `release.yml`)** | Inspected least-privilege permissions, Testcontainers CI verify, frontend build, `npm audit`, Trivy, Syft SBOM, environment gate | **CONFIG VERIFIED** | Unexecuted against GitHub Actions Linux runner until pushed; `ci.yml` gates runtime npm audit only at `critical` (`zod` is `high`). |
| **Backup, Deployment & Demo Scripts (`incidentiq/scripts/**/*.sh`)** | Git Bash `bash -n` syntax validation across all `13` scripts (`backup-postgres.sh`, `restore-postgres.sh`, `verify-backup.sh`, `deploy.sh`, `rollback.sh`, `smoke-test.sh`, `health-check.sh`, `preflight.sh`, demo scripts) | **SYNTAX PASS (`13/13`) / LIVE BLOCKED** | Isolated PostgreSQL restore & smoke-test execution require Docker Engine. |
| **Cloud Deployment** | `docs/deployment/cloud-deployment-guide.md` | **NOT_IMPLEMENTED** | Intentionally unprovisioned (no unauthorized cloud spend). |
