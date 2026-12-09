# Phase 11 Architecture: Production Reliability, Scalability & Performance Optimization

## Module Boundaries
- `com.incidentiq.reliability`: Domain policies (`CacheKeyBuilder`, `RateLimitCategory`, `TokenBucketPolicy`, `CircuitBreakerState`, `SloDefinitions`), application ports/support (`DistributedCachePort`, `DistributedRateLimiterPort`, `CircuitBreakerPort`, `BackpressurePort`, `DistributedLockPort`, `RealtimeCrossInstanceBusPort`, `TrustedClientIpPort`, `PostCommitCacheInvalidation`), and infrastructure adapters (`RedisCacheAsideAdapter`, `RedisTokenBucketRateLimiter`, `RedisDistributedLockAdapter`, `RedisPubSubCrossInstanceBus`, `UnifiedCircuitBreakerAdapter`, `BackpressureCoordinatorAdapter`, `WorkloadBulkheadConfig`, `GracefulShutdownLifecycle`, `ApiRateLimitAndBackpressureFilter`).
- `com.incidentiq.monitoring`: Observability stack (`StructuredJsonLogbackEncoder`, `SloErrorBudgetMetrics`, `HttpSloMetricsFilter`, `RedisReliabilityHealthIndicator`, `DependencyCapabilitiesHealthIndicator`).
- Strictly enforced ArchUnit invariant: `reliability` and `monitoring` never depend on business feature modules; feature modules depend only on `reliability.domain` and `reliability.application`.

## Multi-Instance Horizontal Scalability
1. **Stateless JWT Auth**: RS256 stateless access verification + transactional refresh token rotation in PostgreSQL.
2. **Distributed Rate Limiting**: Atomic Redis Lua token buckets shared across backend replicas.
3. **Cache-Aside + Post-Commit Invalidation**: Versioned `incidentiq:v1:*` keys with jittered TTLs and local stampede protection.
4. **Cross-Instance SSE Fan-Out**: `SseNotificationBrokerAdapter` publishes events to `RedisPubSubCrossInstanceBus` (`incidentiq:v1:realtime:sse`) so connected UI clients receive live updates regardless of which backend instance handled the event.
5. **Kafka Horizontal Consumers & Transactional Outbox**: Claim-fenced outbox publishing and partition-parallel Kafka consumer groups.
