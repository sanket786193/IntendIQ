# IncidentIQ Final Performance Benchmark Report

- **Report Date**: 2026-12-08
- **Status**: `BLOCKED` (Live benchmark execution requires Docker Desktop + running PostgreSQL/pgvector + Kafka + Redis + k6)

---

## 1. Existing Load-Test Suite Inventory (`performance/k6/`)

| Script | Workload Covered |
|---|---|
| `performance/k6/ingestion-single.js` | Single-event log ingestion (`POST /api/v1/logs/ingest`) |
| `performance/k6/ingestion-batch.js` | Batch log ingestion (`POST /api/v1/logs/ingest/batch`) |
| `performance/k6/incident-list.js` | Filtered incident listing (`GET /api/v1/projects/{id}/incidents`) |
| `performance/k6/log-search.js` | Keyset cursor log search (`GET /api/v1/projects/{id}/logs`) |
| `performance/k6/dashboard-load.js` | Cached vs uncached dashboard overview & SLA endpoints |
| `performance/k6/concurrent-users.js` | Multi-user concurrent read/write mix |
| `performance/k6/mixed-workload.js` | Combined ingestion + query + dashboard + lifecycle mix |
| `performance/k6/rate-limit-test.js` | Redis token-bucket `429 Too Many Requests` enforcement |
| `performance/k6/soak-test.js` | Extended endurance run for memory/HikariCP stability |
| `performance/k6/spike-test.js` | Burst load & adaptive backpressure `503` shedding |
| `performance/k6/stress-test.js` | Saturation ceiling & recovery hysteresis |

---

## 2. Execution Status & Environment Blocker

- **Blocker**: `docker info` returned `open //./pipe/docker_engine: The system cannot find the file specified`. Because PostgreSQL (`pgvector`), Apache Kafka, and Redis containers could not be started locally, **no k6 throughput, latency (`p50`/`p95`/`p99`), error rate, Kafka consumer lag, or Redis cache hit/miss numbers were measured in this session.**
- **Policy Compliance**: In accordance with strict reporting rules, no benchmark numbers are fabricated or extrapolated.
- **How to Execute Benchmarks When Docker Is Running**:
  ```bash
  docker compose -f compose.yml --profile observability up -d postgres kafka redis prometheus grafana
  SPRING_PROFILES_ACTIVE=dev INCIDENTIQ_REDIS_ENABLED=true ./mvnw spring-boot:run
  k6 run performance/k6/mixed-workload.js
  ```
