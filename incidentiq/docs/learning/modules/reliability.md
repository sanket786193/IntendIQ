# reliability

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Cross-cutting ports turn a key and cost into admission or a cache key into a typed value. Redis coordinates processes while local fallbacks have narrower scope.

RateLimitCategory uses conservative local policies for login and ingestion, bounded local for management, and fail-closed for AI investigation and knowledge upload on Redis failure. Lua works on a fixed number of fields per key. A shared store reduces replica drift but introduces failure decisions.

## Walk the boundary



[RedisTokenBucketRateLimiter](../../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java)

```java
public RedisTokenBucketRateLimiter(
public RateLimitDecision consume(
List<Object> result = template.execute(
public boolean isDistributedBackendHealthy() {
```



[RedisCacheAsideAdapter](../../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java)

```java
public RedisCacheAsideAdapter(
public <T> Optional<T> get(String key, Class<T> type) {
public <T> T getOrLoad(String key, Duration ttl, Class<T> type, Supplier<T> loader) {
public void put(String key, Object value, Duration ttl) {
public void evict(String key) {
public void evictByPattern(String keyPattern) {
Set<String> matched = template.execute((RedisConnection connection) -> {
public boolean isHealthy() {
String pong = template.execute((RedisConnection conn) -> conn.ping());
public boolean getLastKnownHealthy() {
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — none outside this package. Key tables touched or relied on — no module-owned relational state. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Cross-cutting ports turn a key and cost into admission or a cache key into a typed value. What breaks if you collapse the boundary between RedisTokenBucketRateLimiter and RedisCacheAsideAdapter? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — Redis disappears during a burst. Check each category separately on two JVMs. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [ReliabilityCacheAndRateLimitTest](../../../src/test/java/com/incidentiq/reliability/ReliabilityCacheAndRateLimitTest.java), [ReliabilityRedisPostgresKafkaIntegrationTest](../../../src/test/java/com/incidentiq/reliability/ReliabilityRedisPostgresKafkaIntegrationTest.java), [ReliabilityWebSecuritySliceTest](../../../src/test/java/com/incidentiq/reliability/ReliabilityWebSecuritySliceTest.java), [ResilienceCircuitBreakerBackpressureTest](../../../src/test/java/com/incidentiq/reliability/ResilienceCircuitBreakerBackpressureTest.java), [ResilienceExecutorShutdownTest](../../../src/test/java/com/incidentiq/reliability/ResilienceExecutorShutdownTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [BackpressurePort](../../../src/main/java/com/incidentiq/reliability/application/port/BackpressurePort.java) · application.port.BackpressurePort — interface BackpressurePort
- [CircuitBreakerPort](../../../src/main/java/com/incidentiq/reliability/application/port/CircuitBreakerPort.java) · application.port.CircuitBreakerPort — interface CircuitBreakerPort
- [DistributedCachePort](../../../src/main/java/com/incidentiq/reliability/application/port/DistributedCachePort.java) · application.port.DistributedCachePort — interface DistributedCachePort
- [DistributedLockPort](../../../src/main/java/com/incidentiq/reliability/application/port/DistributedLockPort.java) · application.port.DistributedLockPort — interface DistributedLockPort
- [DistributedRateLimiterPort](../../../src/main/java/com/incidentiq/reliability/application/port/DistributedRateLimiterPort.java) · application.port.DistributedRateLimiterPort — interface DistributedRateLimiterPort
- [RealtimeCrossInstanceBusPort](../../../src/main/java/com/incidentiq/reliability/application/port/RealtimeCrossInstanceBusPort.java) · application.port.RealtimeCrossInstanceBusPort — interface RealtimeCrossInstanceBusPort
- [TrustedClientIpPort](../../../src/main/java/com/incidentiq/reliability/application/port/TrustedClientIpPort.java) · application.port.TrustedClientIpPort — interface TrustedClientIpPort
- [PostCommitCacheInvalidation](../../../src/main/java/com/incidentiq/reliability/application/support/PostCommitCacheInvalidation.java) · application.support.PostCommitCacheInvalidation — afterCommit, evictKeyAfterCommit, evictProjectScopeAfterCommit
- [CacheKeyBuilder](../../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java) · domain.CacheKeyBuilder — projectMetadata, serviceMetadata, dashboardOverview, incidentStatistics, detectionRule, projectInvalidationPattern, hashFilters
- [CircuitBreakerPolicy](../../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerPolicy.java) · domain.CircuitBreakerPolicy — record CircuitBreakerPolicy
- [CircuitBreakerState](../../../src/main/java/com/incidentiq/reliability/domain/CircuitBreakerState.java) · domain.CircuitBreakerState — allowCall, recordSuccess, recordFailure, getState
- [RateLimitCategory](../../../src/main/java/com/incidentiq/reliability/domain/RateLimitCategory.java) · domain.RateLimitCategory — keyPrefix, defaultCapacity, defaultWindow, failureFallbackPolicy, defaultPolicy
- [RateLimitDecision](../../../src/main/java/com/incidentiq/reliability/domain/RateLimitDecision.java) · domain.RateLimitDecision — permit, reject
- [SloDefinitions](../../../src/main/java/com/incidentiq/reliability/domain/SloDefinitions.java) · domain.SloDefinitions — evaluateWithHysteresis, calculateErrorBudget, ErrorBudgetSnapshot
- [TokenBucketPolicy](../../../src/main/java/com/incidentiq/reliability/domain/TokenBucketPolicy.java) · domain.TokenBucketPolicy — perWindow
- [BackpressureCoordinatorAdapter](../../../src/main/java/com/incidentiq/reliability/infrastructure/backpressure/BackpressureCoordinatorAdapter.java) · infrastructure.backpressure.BackpressureCoordinatorAdapter — registerBacklogSupplier, registerQueueUtilization, incrementActiveIngestion, decrementActiveIngestion, evaluateAndAdmit, currentLevel, snapshot
- [RedisCacheAsideAdapter](../../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java) · infrastructure.cache.RedisCacheAsideAdapter — get, getOrLoad, put, evict, evictByPattern, isHealthy, getLastKnownHealthy
- [UnifiedCircuitBreakerAdapter](../../../src/main/java/com/incidentiq/reliability/infrastructure/circuitbreaker/UnifiedCircuitBreakerAdapter.java) · infrastructure.circuitbreaker.UnifiedCircuitBreakerAdapter — allowCall, recordSuccess, recordFailure, currentState, allStates
- [RedisReliabilityConfig](../../../src/main/java/com/incidentiq/reliability/infrastructure/config/RedisReliabilityConfig.java) · infrastructure.config.RedisReliabilityConfig — incidentiqRedisMessageListenerContainer
- [ReliabilityProperties](../../../src/main/java/com/incidentiq/reliability/infrastructure/config/ReliabilityProperties.java) · infrastructure.config.ReliabilityProperties — isRedisEnabled, setRedisEnabled, getInstanceId, setInstanceId, getTrustedProxies, setTrustedProxies, getCache, setCache, getRateLimit, setRateLimit
- [WorkloadBulkheadConfig](../../../src/main/java/com/incidentiq/reliability/infrastructure/executor/WorkloadBulkheadConfig.java) · infrastructure.executor.WorkloadBulkheadConfig — mdcPropagatingTaskDecorator, aiBulkheadExecutor, notificationBulkheadExecutor, maintenanceBulkheadExecutor
- [RedisDistributedLockAdapter](../../../src/main/java/com/incidentiq/reliability/infrastructure/lock/RedisDistributedLockAdapter.java) · infrastructure.lock.RedisDistributedLockAdapter — tryAcquire, release
- [RedisPubSubCrossInstanceBus](../../../src/main/java/com/incidentiq/reliability/infrastructure/pubsub/RedisPubSubCrossInstanceBus.java) · infrastructure.pubsub.RedisPubSubCrossInstanceBus — publish, subscribe, onMessage
- [ApiRateLimitAndBackpressureFilter](../../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/ApiRateLimitAndBackpressureFilter.java) · infrastructure.ratelimit.ApiRateLimitAndBackpressureFilter — shouldNotFilter, doFilterInternal
- [RedisTokenBucketRateLimiter](../../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java) · infrastructure.ratelimit.RedisTokenBucketRateLimiter — consume, isDistributedBackendHealthy
- [TrustedProxyClientIpResolver](../../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/TrustedProxyClientIpResolver.java) · infrastructure.ratelimit.TrustedProxyClientIpResolver — resolveClientIp
- [GracefulShutdownLifecycle](../../../src/main/java/com/incidentiq/reliability/infrastructure/shutdown/GracefulShutdownLifecycle.java) · infrastructure.shutdown.GracefulShutdownLifecycle — registerDrainHook, start, stop, isRunning, getPhase
