package com.incidentiq.reliability.infrastructure.ratelimit;

import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Atomic Redis Lua token-bucket distributed rate limiter with category-specific
 * failure fallback policies (FAIL_CLOSED, CONSERVATIVE_LOCAL, BOUNDED_LOCAL).
 */
@Component
public class RedisTokenBucketRateLimiter implements DistributedRateLimiterPort {

    private static final Logger log = LoggerFactory.getLogger(RedisTokenBucketRateLimiter.class);
    private static final int MAX_LOCAL_BUCKETS = 20_000;
    private static final String TOKEN_BUCKET_LUA = """
            local key = KEYS[1]
            local capacity = tonumber(ARGV[1])
            local refill_per_ms = tonumber(ARGV[2])
            local now_ms = tonumber(ARGV[3])
            local cost = tonumber(ARGV[4])
            local ttl_seconds = tonumber(ARGV[5])
            local data = redis.call('HMGET', key, 'tokens', 'last_refill_ms')
            local tokens = tonumber(data[1])
            local last_refill = tonumber(data[2])
            if tokens == nil then
              tokens = capacity
              last_refill = now_ms
            else
              local elapsed = math.max(0, now_ms - last_refill)
              tokens = math.min(capacity, tokens + (elapsed * refill_per_ms))
              last_refill = now_ms
            end
            local allowed = 0
            local retry_after_sec = 0
            if tokens >= cost then
              tokens = tokens - cost
              allowed = 1
            else
              local deficit = cost - tokens
              if refill_per_ms > 0 then
                retry_after_sec = math.ceil((deficit / refill_per_ms) / 1000.0)
              else
                retry_after_sec = ttl_seconds
              end
              if retry_after_sec < 1 then retry_after_sec = 1 end
            end
            redis.call('HMSET', key, 'tokens', string.format('%.6f', tokens), 'last_refill_ms', tostring(last_refill))
            redis.call('EXPIRE', key, ttl_seconds)
            return {allowed, math.floor(tokens), retry_after_sec}
            """;

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ReliabilityProperties properties;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final Clock clock;
    @SuppressWarnings("rawtypes")
    private final DefaultRedisScript<List> tokenBucketScript;
    private final ConcurrentHashMap<String, LocalBucket> localBuckets = new ConcurrentHashMap<>();
    private final AtomicBoolean distributedHealthy = new AtomicBoolean(true);

    public RedisTokenBucketRateLimiter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ReliabilityProperties properties,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            Clock clock
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.properties = properties;
        this.meterRegistryProvider = meterRegistryProvider;
        this.clock = clock;
        this.tokenBucketScript = new DefaultRedisScript<>();
        this.tokenBucketScript.setScriptText(TOKEN_BUCKET_LUA);
        this.tokenBucketScript.setResultType(List.class);
    }

    @Override
    public RateLimitDecision consume(
            RateLimitCategory category,
            TokenBucketPolicy policyOverride,
            String key,
            long cost
    ) {
        long normalizedCost = Math.max(1L, cost);
        TokenBucketPolicy policy = policyOverride != null ? policyOverride : category.defaultPolicy();
        String redisKey = "incidentiq:v1:rl:" + category.keyPrefix() + ":" + (key == null ? "anonymous" : key);
        double refillPerMilli = policy.refillTokensPerSecond() / 1000.0;
        long ttlSeconds = Math.max(5L, policy.bucketTtl().toSeconds());

        if (!properties.isRedisEnabled()) {
            RateLimitDecision decision = consumeLocal(redisKey, policy, refillPerMilli, ttlSeconds, normalizedCost, false, "local_memory");
            recordDecision(category, decision);
            return decision;
        }

        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template != null) {
            try {
                long nowMs = clock.millis();
                @SuppressWarnings("unchecked")
                List<Object> result = template.execute(
                        tokenBucketScript,
                        List.of(redisKey),
                        String.valueOf(policy.capacity()),
                        Double.toString(refillPerMilli),
                        String.valueOf(nowMs),
                        String.valueOf(normalizedCost),
                        String.valueOf(ttlSeconds)
                );
                if (result != null && result.size() >= 3) {
                    distributedHealthy.set(true);
                    long allowedFlag = toLong(result.get(0));
                    long remaining = toLong(result.get(1));
                    long retryAfter = toLong(result.get(2));
                    RateLimitDecision decision = allowedFlag == 1L
                            ? RateLimitDecision.permit(remaining, false, "redis_token_bucket")
                            : RateLimitDecision.reject(retryAfter, false, "redis_token_bucket");
                    recordDecision(category, decision);
                    return decision;
                }
            } catch (Exception ex) {
                distributedHealthy.set(false);
                log.warn("Redis rate limiter degraded for category={}: {}", category.name(), ex.getMessage());
            }
        } else {
            distributedHealthy.set(false);
        }

        RateLimitDecision fallbackDecision = handleRedisFailureFallback(category, policy, redisKey, normalizedCost);
        recordDecision(category, fallbackDecision);
        return fallbackDecision;
    }

    @Override
    public boolean isDistributedBackendHealthy() {
        return !properties.isRedisEnabled() || distributedHealthy.get();
    }

    private RateLimitDecision handleRedisFailureFallback(
            RateLimitCategory category,
            TokenBucketPolicy policy,
            String redisKey,
            long cost
    ) {
        return switch (category.failureFallbackPolicy()) {
            case FAIL_CLOSED -> {
                incrementFallbackMetric(category, "fail_closed");
                yield RateLimitDecision.reject(30L, true, "redis_unavailable_fail_closed");
            }
            case CONSERVATIVE_LOCAL -> {
                incrementFallbackMetric(category, "conservative_local");
                TokenBucketPolicy conservative = new TokenBucketPolicy(
                        category,
                        Math.max(1L, policy.capacity() / 2L),
                        Math.max(0.05, policy.refillTokensPerSecond() / 2.0),
                        policy.bucketTtl());
                yield consumeLocal(
                        redisKey,
                        conservative,
                        conservative.refillTokensPerSecond() / 1000.0,
                        Math.max(5L, conservative.bucketTtl().toSeconds()),
                        cost,
                        true,
                        "conservative_local_fallback");
            }
            case BOUNDED_LOCAL -> {
                incrementFallbackMetric(category, "bounded_local");
                yield consumeLocal(
                        redisKey,
                        policy,
                        policy.refillTokensPerSecond() / 1000.0,
                        Math.max(5L, policy.bucketTtl().toSeconds()),
                        cost,
                        true,
                        "bounded_local_fallback");
            }
        };
    }

    private RateLimitDecision consumeLocal(
            String bucketKey,
            TokenBucketPolicy policy,
            double refillPerMilli,
            long ttlSeconds,
            long cost,
            boolean degradedFallback,
            String source
    ) {
        if (localBuckets.size() >= MAX_LOCAL_BUCKETS) {
            localBuckets.clear();
        }
        long nowMs = clock.millis();
        LocalBucket bucket = localBuckets.computeIfAbsent(bucketKey, k -> new LocalBucket(policy.capacity(), nowMs));
        synchronized (bucket) {
            long elapsedMs = Math.max(0L, nowMs - bucket.lastRefillMs);
            bucket.tokens = Math.min(policy.capacity(), bucket.tokens + elapsedMs * refillPerMilli);
            bucket.lastRefillMs = nowMs;
            if (bucket.tokens >= cost) {
                bucket.tokens -= cost;
                return RateLimitDecision.permit((long) Math.floor(bucket.tokens), degradedFallback, source);
            }
            double deficit = cost - bucket.tokens;
            long retryAfter = refillPerMilli > 0
                    ? (long) Math.ceil((deficit / refillPerMilli) / 1000.0)
                    : ttlSeconds;
            return RateLimitDecision.reject(Math.max(1L, retryAfter), degradedFallback, source);
        }
    }

    private long toLong(Object val) {
        if (val instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(val));
    }

    private void recordDecision(RateLimitCategory category, RateLimitDecision decision) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            registry.counter(
                    "incidentiq.ratelimit.decisions",
                    "category", category.keyPrefix(),
                    "outcome", decision.allowed() ? "allowed" : "rejected",
                    "fallback", String.valueOf(decision.fallbackUsed())
            ).increment();
        }
    }

    private void incrementFallbackMetric(RateLimitCategory category, String mode) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            registry.counter(
                    "incidentiq.ratelimit.fallbacks",
                    "category", category.keyPrefix(),
                    "mode", mode
            ).increment();
        }
    }

    private static final class LocalBucket {
        double tokens;
        long lastRefillMs;

        LocalBucket(double tokens, long lastRefillMs) {
            this.tokens = tokens;
            this.lastRefillMs = lastRefillMs;
        }
    }
}
