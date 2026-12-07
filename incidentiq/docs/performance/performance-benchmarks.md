# Performance Benchmarks & k6 Load Testing Suite

## k6 Benchmark Scripts (`performance/k6/`)
- `ingestion-single.js`: Single-event API key ingestion throughput and latency SLO (`p95<250ms, p99<500ms`)
- `ingestion-batch.js`: Batch log ingestion (100 events/request) throughput benchmark (`p95<500ms`)
- `incident-list.js`: Authenticated project incident list queries under load
- `log-search.js`: Severity-filtered project log search queries
- `dashboard-load.js`: Cached dashboard overview (`range=24h`) load (`p95<200ms`)
- `concurrent-users.js`: Ramp to 100 concurrent dashboard/incident/inbox users
- `mixed-workload.js`: Concurrent ingestion + interactive browsing scenario
- `rate-limit-test.js`: Verifies HTTP 429 enforcement & `X-RateLimit-Remaining` headers
- `stress-test.js`: Escalating VUs up to 250 verifying zero 5xx crashes / graceful `429` or `503` backpressure
- `spike-test.js`: Instant spike to 300 VUs testing admission shedding recovery
- `soak-test.js`: 15-minute sustained stability & leak test

## Database & Pool Tuning
- `V11__phase11_performance_indexes.sql`: Partial and composite indexes on `log_events` (`idx_log_events_project_env_occurred`, `idx_log_events_project_errors_occurred`), `incidents` (`idx_incidents_project_active_created`, `idx_incidents_project_resolved_at`), and `notifications` (`idx_notifications_user_unread`).
- HikariCP tuned in `application.yml`: `maximum-pool-size: 25`, `minimum-idle: 5`, `connection-timeout: 5000ms`, `keepalive-time: 60000ms`, `leak-detection-threshold: 10000ms`.

## Execution Status
- Automated k6 benchmark execution requires a live PostgreSQL + Kafka + Redis stack (`k6 run performance/k6/...`) and has not yet been executed in this offline build environment (`NOT_RUN_REQUIRES_LIVE_STACK`). Never extrapolate synthetic throughput numbers.
