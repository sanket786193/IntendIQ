# Phase 11 Reliability & Observability Verification Plan

## Unit & Slice Verification (Non-Docker Offline Suite)
- `ReliabilityCacheAndRateLimitTest`: Verifies `CacheKeyBuilder` scoping & bounds, `RedisCacheAsideAdapter` hits/misses/jittered puts/eviction/fallback, `RedisTokenBucketRateLimiter` Lua execution & `FAIL_CLOSED`/`CONSERVATIVE_LOCAL` Redis outage fallbacks, `TrustedProxyClientIpResolver` spoofing resistance, and `RedisDistributedLockAdapter` mutual exclusion.
- `ResilienceCircuitBreakerBackpressureTest`: Verifies `CLOSED -> OPEN -> HALF_OPEN -> CLOSED` transitions with Micrometer counters, bounded half-open probe rejection, `BackpressureCoordinatorAdapter` hysteresis load shedding, and `GracefulShutdownLifecycle` clean stop.
- `MonitoringLoggingAndSloTest`: Verifies `StructuredJsonLogbackEncoder` JSON structure, MDC propagation (`WorkloadBulkheadConfig`), secret/CRLF sanitization, and `SloErrorBudgetMetrics` + `HttpSloMetricsFilter`.
- `ReliabilityWebSecuritySliceTest`: Verifies `ApiRateLimitAndBackpressureFilter` HTTP `429` ProblemDetails (`Retry-After`), `503` backpressure shedding, and `503` fail-closed quota rejection.
- `ArchitectureFitnessTest`: Enforces `reliability` and `monitoring` module independence, framework-free domain rules, and cycle-free modular monolith boundaries.

## Integration Verification (Requires Docker Desktop)
- `ReliabilityRedisPostgresKafkaIntegrationTest`: Exercises real Redis 7.4 Testcontainer (`RedisTestcontainersConfiguration`) alongside PostgreSQL 16 (`TestcontainersConfiguration`) for atomic Lua token buckets, cache-aside single-flight + eviction, SET NX advisory locks, and Redis Pub/Sub cross-instance SSE fan-out.
