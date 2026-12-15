# 16 redis mastery

[Contents](README.md) · [17 concurrency mastery](17-concurrency-mastery.md) →

Treat Redis as coordination and derived state. Base configuration defaults Redis off while production defaults it on. Project and service metadata TTLs are 10 minutes and dashboard and incident statistics TTLs 45 seconds in application.yml. TTL limits lifetime, not the authority of a cached value.



[CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java)

```java
public static final String KEY_VERSION = "v1";
return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":metadata");
return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":service:" + serviceId);
return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + scope + ":dashboard:" + hashFilters(filters));
return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":incident-statistics:" + hashFilters(filters));
return bound("incidentiq:" + KEY_VERSION + ":project:" + projectId + ":detection-rule:" + ruleId + ":r" + revision);
return "incidentiq:" + KEY_VERSION + ":project:" + projectId + ":*";
public static String hashFilters(Map<String, ?> filters) {
TreeMap<String, String> sorted = new TreeMap<>();
sorted.put(entry.getKey().trim(), String.valueOf(entry.getValue()).trim());
String canonical = sorted.toString();
```



[RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java)

```java
local data = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
local elapsed = math.max(0, now_ms - last_refill)
tokens = math.min(capacity, tokens + (elapsed * refill_per_ms))
redis.call('HMSET', key, 'tokens', string.format('%.6f', tokens), 'last_refill_ms', tostring(last_refill))
redis.call('EXPIRE', key, ttl_seconds)
case FAIL_CLOSED -> {
case CONSERVATIVE_LOCAL -> {
case BOUNDED_LOCAL -> {
synchronized (bucket) {
```

A token bucket stores fractional credit. The shared script makes refill, debit and expiry indivisible at one Redis key. If local fallback gives two replicas independent balances, aggregate capacity can increase. Closed fallback sacrifices availability instead. Cache values are serialized strings. Per-process locks limit a stampede of simultaneous misses, while repeated requests for nonexistent records can still penetrate the cache.

### Why version cache keys?

[CacheKeyBuilder](../../src/main/java/com/incidentiq/reliability/domain/CacheKeyBuilder.java) · A namespace separates incompatible serialized shapes. Project identity and filter hashes distinguish views.

**Try it** — What if two users have different inbox counts? Write a counterexample before reading the answer key.

### What if a cache read fails?

[RedisCacheAsideAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/cache/RedisCacheAsideAdapter.java) · The adapter can return an empty result and load from source. The database remains authoritative for these reads.

**Try it** — Could graceful degradation still cause an outage? Write a counterexample before reading the answer key.

### Why evict after commit?

[PostCommitCacheInvalidation](../../src/main/java/com/incidentiq/reliability/application/support/PostCommitCacheInvalidation.java) · A precommit miss could refill from old committed data. A transaction callback delays invalidation until success.

**Try it** — What if eviction fails? Write a counterexample before reading the answer key.

### How do replicas share a budget?

[RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java) · A Lua operation reads and updates a Redis hash atomically. One key holds tokens and last refill time with expiration.

**Try it** — Why avoid separate get and set? Write a counterexample before reading the answer key.

### Why distinguish 429 from 503?

[ApiRateLimitAndBackpressureFilter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/ApiRateLimitAndBackpressureFilter.java) · Ordinary quota exhaustion differs from a failed closed backend. The filter maps the decision source to a response.

**Try it** — How should clients retry? Write a counterexample before reading the answer key.

### Why compare ownership before unlock?

[RedisDistributedLockAdapter](../../src/main/java/com/incidentiq/reliability/infrastructure/lock/RedisDistributedLockAdapter.java) · A lease can expire and another client can acquire the key. A conditional Lua delete protects a successor.

**Try it** — Does that fence old database writes? Write a counterexample before reading the answer key.

### Can cached metadata grant membership?

[ProjectLifecycleService](../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java) · Access is checked before returning project data. Caching reduces metadata reads while authorization still requires scope.

**Try it** — What is cache penetration here? Write a counterexample before reading the answer key.

### Is the subscriber registry Redis Pub/Sub?

[SseNotificationBrokerAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseNotificationBrokerAdapter.java) · It is a process-local concurrent map. A subscriber resides on one application instance.

**Try it** — How would you scale stream fan-out? Write a counterexample before reading the answer key.
