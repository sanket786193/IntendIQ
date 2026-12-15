# Full-Stack Performance & Scalability Audit

- **Verification Date**: 2026-12-15 (Commit `480e536`)
- **Runtime Benchmark Status**: `BLOCKED` (Docker Desktop offline and `k6` / `psql` absent on host PATH — **zero live RPS, p95/p99 latency, or cache hit-rate measurements fabricated**).

---

## 1. Static Full-Stack Scalability Verification

| Layer | Implemented Guardrails & Bounds | Source Evidence |
|---|---|---|
| **Ingestion Path** | `IngestionPayloadSizeFilter` (`max-payload-bytes: 2MB`), max batch size `500`, `DistributedIngestionRateLimiterAdapter` (`60 req/min`, `10k events/min`, max concurrent `32`), JDBC batch inserts (`batch-size: 200`). | `application.yml`, `IngestionWebSecuritySliceTest` |
| **Database & Queries** | Keyset cursor pagination (`GET /logs`), bounded page limits (`limit <= 200` incidents, `size <= 100` services/projects), `open-in-view: false`, HikariCP pool bounds (`max=25`, `leak-detection-threshold=10s`), `V11` performance indexes, `date_bin` dashboard rollups capped at `LIMIT 500`. | `application.yml`, `V11__phase11_performance_indexes.sql`, `JdbcDashboardQueryAdapter.java` |
| **Redis Caching & Quota Enforcement** | Cache-aside TTLs (`dashboard-overview-ttl: 45s`, metadata `10m`) with jitter (`0.15`) & stampede lock (`150ms`); Lua script token bucket; Adaptive backpressure thresholds (`75%`/`90%` DB pool, `80%`/`92%` heap, `5k`/`15k` outbox backlog). | `application.yml`, `ApiRateLimitAndBackpressureFilter.java`, `ReliabilityCacheAndRateLimitTest` |
| **Frontend Bundle & Rendering** | Lazy route code splitting per page + Vite `manualChunks` (`react-vendor`, `query-vendor`, `charts-vendor` 407 kB lazy-only, `forms-vendor`). Entry JS remains `66.74 kB` (`17.91 kB` gzip). `LogExplorerPage` uses cursor pagination + 300ms input debouncing + `AbortSignal` request cancellation. | `frontend/vite.config.ts`, Vite build output, `LogExplorerPage.tsx` |
| **Load Test Suite Readiness** | `11` modular k6 scripts under `incidentiq/performance/k6/` (`ingestion-single.js`, `ingestion-batch.js`, `mixed-workload.js`, `rate-limit-test.js`, `spike-test.js`, `stress-test.js`, `soak-test.js`, etc.). | `performance/k6/*.js` |

---

## 2. Live Execution Command (When Host Docker + k6 Are Available)

```bash
docker compose -f compose.yml --profile observability up -d postgres kafka redis prometheus grafana
SPRING_PROFILES_ACTIVE=dev INCIDENTIQ_REDIS_ENABLED=true ./mvnw spring-boot:run
k6 run performance/k6/mixed-workload.js
```
