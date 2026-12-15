# IncidentIQ Release Readiness Checklist

- **Evaluation Date**: 2026-12-08
- **Evaluated Branch**: `Incident-Lifecycle-Management`
- **Overall Gate Result**: **BLOCKED ON DOCKER-DEPENDENT RUNTIME GATES** (Ready for local/CI execution once Docker daemon runs; not ready for blind production release without running Testcontainers & live Compose verification).

| Release Gate | Status | Evidence / Blocker |
|---|---|---|
| Backend compiles cleanly (`Java 21`) | `PASS` | `.\mvnw.cmd clean verify -o -B -DskipITs` compiled `1,045` main and `61` test Java files (`BUILD SUCCESS`). |
| Frontend builds cleanly (`Vite` + `tsc`) | `PASS` | `npm run lint`, `npm test` (`7/7`), and `npm run build` exited `0` (`dist/` generated with chunk splitting). |
| Required unit & slice tests pass | `PASS` | `173/173` non-Docker unit, `@WebMvcTest`, security, AI/RAG eval & ArchUnit tests passed across `44` Surefire suites (`0` failures/errors/skipped). JaCoCo non-Docker coverage: `48.92%` overall line (`76.54%` domain line, `62.11%` application line; infrastructure ITs skipped via `-DskipITs`). |
| Required integration tests pass | `BLOCKED` | `*IntegrationTest` & `IncidentIqApplicationTests` skipped (`-DskipITs`) because Docker Desktop daemon is offline. |
| Critical E2E Playwright tests pass | `BLOCKED` | `frontend/e2e/incidentiq.spec.ts` requires running Postgres + Kafka + Backend + Frontend (`Docker` offline). |
| Database migrations succeed (`V1`–`V11`) | `BLOCKED` | SQL migrations verified statically; live Flyway execution requires PostgreSQL container. |
| Kafka event processing works | `BLOCKED` | Unit-verified (`OutboxPublisherAndEventProcessingTest`); live broker execution requires Kafka container. |
| Redis integration works | `BLOCKED` | Unit-verified (`ReliabilityCacheAndRateLimitTest`); live Redis execution (`ReliabilityRedisPostgresKafkaIntegrationTest`) requires Docker. |
| Project isolation tests pass | `PASS (Unit/Slice)` / `BLOCKED (DB)` | Verified across all module `@WebMvcTest` slices and `CacheKeyBuilder` tests; DB integration isolation awaits Docker. |
| Authentication & RBAC work | `PASS (Unit/Slice)` | `LoginServiceTest`, `RefreshTokenServiceTest`, `WebSecuritySliceTest` (`6/6`), `ProductionConfigurationValidatorTest`. |
| No unresolved critical (P0) security findings | `PASS` | All discovered P0 defects (`AesSecretCipherAdapter` / `SecureServiceCredentialCryptoAdapter` prod fallback, `recoverExpiredLeases()` TX boundary) fixed & tested; `npm audit` `zod` high advisory & `tinypool` dev-only critical advisory documented. |
| No known P0 business defects | `PASS` | P0 & P1 DTO/route mismatches fixed in Phase 12. |
| Production configuration available (`application-prod.yml`, `ProductionConfigurationValidator`) | `PASS` | Fail-fast validation active for `prod` profile. |
| Production Dockerfiles & Compose (`compose.prod.yml`, Nginx) | `PASS (Static)` / `BLOCKED (Build)` | `Dockerfile`, `frontend/Dockerfile`, `compose.prod.yml`, `infra/nginx/*.conf` implemented; `docker build` / `compose up` require Docker daemon. |
| Secrets externalized | `PASS` | Zero real credentials in repo; `.env.example` contains placeholders only. |
| Backup, recovery & deployment scripts exist | `PASS (Scripts)` / `BLOCKED (Restore Test)` | `scripts/backup/*`, `scripts/deployment/*`, `scripts/demo/*` implemented; live restore test requires Docker. |
| Monitoring & alerting configured | `PASS (Static)` | `prometheus.yml`, `prometheus.prod.yml`, `incidentiq-alerts.yml`, `12` Grafana dashboards, `MonitoringLoggingAndSloTest` (`3/3`). |
| AI provider verification documented | `PASS` | Deterministic `TEST` provider (`20` AI + `20` RAG scenarios) verified; live OpenAI/Ollama explicitly marked `IMPLEMENTED_UNVERIFIED`. |
| OpenAPI & Postman documentation accurate | `PASS` | `docs/api/openapi.json` exported from live Spring MVC controllers; unified Postman collection created under `docs/api/postman/`. |
| Demonstration workflow reproducible | `PASS (Scripts)` / `BLOCKED (Live Run)` | `scripts/demo/*.sh` & `examples/log-generator/LogGenerator.java` ready; live execution requires running stack. |
