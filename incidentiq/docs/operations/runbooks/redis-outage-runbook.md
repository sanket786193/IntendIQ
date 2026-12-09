# Runbook: Redis Outage or Degraded Latency

## Detection Signals
- Alert: `IncidentIqRedisFallbackActive`
- Health endpoint (`/actuator/health`): `redisReliability.details.redisMode = DEGRADED_FALLBACK_ACTIVE`
- Metrics: `rate(incidentiq_cache_operations_total{outcome="fallback"}[5m]) > 0`, `rate(incidentiq_ratelimit_fallbacks_total[5m]) > 0`

## Automated Fallback Behavior
- **Caches**: `RedisCacheAsideAdapter` catches Redis exceptions and falls back directly to authoritative PostgreSQL queries.
- **Rate Limits**:
  - `FAIL_CLOSED` (`ai_investigation`, `knowledge_upload`, `integration_test`): returns HTTP `503 SERVICE_UNAVAILABLE` (`Retry-After: 30`) to prevent unbounded LLM/embedding spend during quota outage.
  - `CONSERVATIVE_LOCAL` (`login`, `registration`, `log_ingestion`, `rule_simulation`, `sse_connection`): halves per-instance token limits locally.
  - `BOUNDED_LOCAL` (`management_api`): falls back to bounded per-instance token bucket.
- **SSE Cross-Instance Pub/Sub**: degrades to local instance delivery until Redis reconnects.

## Investigation & Recovery Steps
1. Verify Redis container health: `docker compose ps redis` and `REDISCLI_AUTH=$REDIS_PASSWORD redis-cli ping`.
2. Check memory & evictions: `redis-cli info memory` and `redis-cli info stats | grep evicted_keys`.
3. Inspect network reachability between backend and `REDIS_HOST:REDIS_PORT`.
4. Note: PostgreSQL remains authoritative; no business data loss occurs from Redis outage. Once Redis recovers, rate limiters and cache hits resume automatically without restarting the backend.
