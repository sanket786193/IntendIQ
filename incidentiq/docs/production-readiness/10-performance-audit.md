# 10 — Performance & Observability Audit

- **Audit Date**: 2026-12-10
- **Live Load Test & EXPLAIN ANALYZE Status**: **`BLOCKED`** — Docker Desktop offline, `k6` and `psql` not installed locally. Zero throughput or latency claims are fabricated.

---

## Inspected Performance & Observability Mechanisms

- **Indexes & Query Discipline**: `V11__phase11_performance_indexes.sql` defines targeted partial/composite indexes for active incidents, unread notifications, and time-range log queries; keyset cursor pagination avoids deep `OFFSET` scans in `JdbcLogSearchAdapter`; retention schedulers (`LogRetentionScheduler`, `OutboxAndReceiptRetentionService`, `DetectionObservationRetentionService`) prune bounded retention windows.
- **Caching & Load Shedding**: `RedisCacheAsideAdapter` (project-scoped keys, single-flight stampede locks, jittered TTL, post-commit invalidation) + `RedisTokenBucketRateLimiter` (atomic Lua scripts + bounded local fallback) + `ApiRateLimitAndBackpressureFilter` (route-based throttling + outbox hysteresis backpressure).
- **Observability Stack**: `StructuredJsonLogbackEncoder` (correlation/trace MDC), `HttpSloMetricsFilter`, `SloErrorBudgetMetrics` (`MonitoringLoggingAndSloTest` `3/3`), custom dependency health indicators, 9 Prometheus alert rules (`incidentiq-alerts.yml`), private `prometheus.prod.yml`, OpenTelemetry collector/Tempo config, and 12 Grafana dashboards.
- **Remaining Work**: Execute `incidentiq/performance/k6/` workloads and PostgreSQL `EXPLAIN ANALYZE` against a live Docker Compose stack to establish measured baseline latency/throughput.
