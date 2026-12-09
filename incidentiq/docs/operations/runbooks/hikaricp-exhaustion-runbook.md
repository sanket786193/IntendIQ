# Runbook: PostgreSQL Connection Pool (HikariCP) Exhaustion

## Detection Signals
- Alert: `IncidentIqHikariPoolExhausted` (`hikaricp_connections_active / hikaricp_connections_max > 0.85`)
- Symptom: rising `hikaricp_connections_pending`, DB query timeouts, or `BackpressureLevel = ELEVATED / CRITICAL`.

## Immediate Mitigation
1. Check `BackpressureLevel` via `/actuator/health` -> `capabilities.details.backpressureLevel`. Non-critical AI and simulation requests automatically shed at `ELEVATED` (75%).
2. Query PostgreSQL `pg_stat_activity` for long-running queries or lock contention:
   `SELECT pid, state, now() - query_start AS duration, wait_event_type, left(query, 120) FROM pg_stat_activity WHERE datname = 'incidentiq' ORDER BY duration DESC;`
3. Verify external HTTP/LLM calls are NOT invoked inside `@Transactional` blocks (by design, `ProviderResilienceGuard` and `OutboxPublishCoordinator` run external I/O outside DB transactions).
4. Review leak detection warnings in JSON logs (`leak-detection-threshold: 10000ms`).
5. Confirm `V11__phase11_performance_indexes.sql` partial indexes exist on `log_events`, `incidents`, and `notifications`.
