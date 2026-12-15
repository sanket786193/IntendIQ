# Runtime Environment & Infrastructure Verification Report

- **Verification Timestamp**: 2026-12-15 (Session commit `480e536`)
- **Host Operating System**: Windows (PowerShell 5.1)
- **Overall Environment Status**: `PARTIALLY_AVAILABLE` — Local Java 24 (`--release 21`) & Node v22.16.0 toolchains work offline and pass full unit/slice/frontend verification; container-backed infrastructure (`Docker Desktop`, `PostgreSQL`, `Kafka`, `Redis`, `Mailpit`, `k6`, `psql`) is unavailable in this environment.

---

## 1. Local Toolchain & Infrastructure Check Results

| Component / Check | Command Executed | Observed Result | Classification |
|---|---|---|---|
| **Git Repository Baseline** | `git -C incidentiq rev-parse --short HEAD` | `480e536` | `VERIFIED` |
| **Java SDK** | `JAVA_HOME="C:\Program Files\Java\jdk-24"; java -version` | Java `24.0.2` (Maven compiles with `--release 21`) | `VERIFIED` |
| **Node.js Toolchain** | `node -v` | `v22.16.0` | `VERIFIED` |
| **Docker Engine** | `docker info` | Hung / Docker Desktop Windows named pipe (`dockerDesktopLinuxEngine`) offline | `BLOCKED` |
| **Docker Compose Static Config** | Previously verified (`compose.yml` & `compose.prod.yml`) | Valid YAML structure; runtime `up -d` blocked by offline daemon | `BLOCKED` |
| **PostgreSQL CLI (`psql`)** | `Get-Command psql` | Not installed on host PATH | `BLOCKED` |
| **k6 Load Runner** | `Get-Command k6` | Not installed on host PATH | `BLOCKED` |
| **Backend Build & Unit/Slice Tests** | `.\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"` | Clean compile (`1,045` main, `64` test `.java` files), Surefire + ArchUnit pass, Failsafe skipped via `-DskipITs` | `VERIFIED_OFFLINE` |
| **Frontend Build & Vitest** | `npm run typecheck; npm test; npm run build` | `tsc --noEmit` (`0` errors), Vitest `26/26` passed (`3` files), Vite production bundle succeeded | `VERIFIED_OFFLINE` |
| **Testcontainers (`*IntegrationTest`)** | 11 `*IntegrationTest.java` + `IncidentIqApplicationTests.java` | Skipped (`-DskipITs`); requires live Docker daemon | `BLOCKED` |
| **Playwright Full-Stack E2E** | `frontend/e2e/incidentiq.spec.ts` | Ready (`143` lines), requires running Compose stack + backend + Vite preview | `BLOCKED` |
| **Live AI Providers (OpenAI / Ollama)** | `INCIDENTIQ_AI_ENABLED`, `INCIDENTIQ_RAG_ENABLED` | Disabled in `.env.example` / default offline mode; live keys & GPU runtime absent | `BLOCKED` |

---

## 2. Production Configuration & Profile Verification

1. **`src/main/resources/application.yml`**:
   - Sets safe defaults: `jpa.open-in-view: false`, `jpa.hibernate.ddl-auto: validate`, `flyway.enabled: true`, `server.shutdown: graceful`, `ai.enabled: false`, `rag.enabled: false`, `reliability.redis-enabled: false`, `notification.webhook.allow-private-targets: false`.
   - **Fixed during audit (`DEF-INT-004`)**: Added `spring.servlet.multipart.max-file-size: ${MULTIPART_MAX_FILE_SIZE:10MB}` and `max-request-size: ${MULTIPART_MAX_REQUEST_SIZE:12MB}` to match `incidentiq.rag.documents.max-upload-bytes: 10485760` and Nginx `client_max_body_size 15m`.
2. **`src/main/resources/application-prod.yml` + `ProductionConfigurationValidator.java`**:
   - Explicitly disables `springdoc.api-docs` and `swagger-ui`, requires `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`, requires external RS256 PEM keys (`ephemeral-test-keys: false`), requires `SERVICE_CREDENTIAL_HMAC_SECRET` (>= 32 chars), rejects default `incidentiq-dev-redis` password, rejects `allow-private-targets: true`, and rejects wildcard `*` CORS origins (`ProductionConfigurationValidatorTest` passes).
3. **Edge & Container Config (`compose.prod.yml`, `infra/nginx/*.conf`, `frontend/nginx.conf`, `infra/prometheus/*.yml`)**:
   - `frontend/Dockerfile` builds static assets (`node`) and runs Nginx unprivileged on `:8080`.
   - `infra/nginx/default.conf` configures TLSv1.2/1.3, HSTS, strict CSP (`default-src 'self'`), `proxy_buffering off` + `proxy_read_timeout 3600s` for SSE `/api/`, allows only `/actuator/health(/liveness|/readiness)?$`, and returns `403` for external `/actuator`, `/v3/api-docs`, and `/swagger-ui` probes.
   - `compose.prod.yml` isolates `postgres`, `kafka`, `redis`, `prometheus`, `otel-collector`, `tempo`, and `grafana` on the internal Docker bridge network (`internal`).
