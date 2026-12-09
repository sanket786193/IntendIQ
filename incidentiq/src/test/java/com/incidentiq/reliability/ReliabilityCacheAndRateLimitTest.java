package com.incidentiq.reliability;

import com.incidentiq.reliability.application.support.PostCommitCacheInvalidation;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import com.incidentiq.reliability.infrastructure.cache.RedisCacheAsideAdapter;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import com.incidentiq.reliability.infrastructure.lock.RedisDistributedLockAdapter;
import com.incidentiq.reliability.infrastructure.ratelimit.RedisTokenBucketRateLimiter;
import com.incidentiq.reliability.infrastructure.ratelimit.TrustedProxyClientIpResolver;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReliabilityCacheAndRateLimitTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    @Test
    void cacheKeyBuilderEnforcesProjectScopingDeterminismAndLengthBounds() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        String k1 = CacheKeyBuilder.dashboardOverview(p1, null, Map.of("b", "2", "a", "1"));
        String k2 = CacheKeyBuilder.dashboardOverview(p1, null, Map.of("a", "1", "b", "2"));
        String kOtherProject = CacheKeyBuilder.dashboardOverview(p2, null, Map.of("a", "1", "b", "2"));

        assertThat(k1).isEqualTo(k2).isNotEqualTo(kOtherProject);
        assertThat(k1).startsWith("incidentiq:v1:project:" + p1 + ":dashboard:");
        assertThat(k1.length()).isLessThanOrEqualTo(180);
    }

    @Test
    @SuppressWarnings("unchecked")
    void cacheAsideServesHitsEvictsAndFallsBackOnRedisFailure() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        ReliabilityProperties props = new ReliabilityProperties();
        props.setRedisEnabled(true);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RedisCacheAsideAdapter adapter = new RedisCacheAsideAdapter(
                providerOf(redis), MAPPER, props, providerOf(registry), Clock.systemUTC());

        String key = CacheKeyBuilder.projectMetadata(UUID.randomUUID());
        when(ops.get(key)).thenReturn(null, null, "\"loaded-value\"");
        AtomicInteger loaderCalls = new AtomicInteger();

        String first = adapter.getOrLoad(key, Duration.ofMinutes(5), String.class, () -> {
            loaderCalls.incrementAndGet();
            return "loaded-value";
        });
        assertThat(first).isEqualTo("loaded-value");
        assertThat(loaderCalls.get()).isEqualTo(1);
        verify(ops, times(1)).set(anyString(), anyString(), any(Duration.class));

        String second = adapter.getOrLoad(key, Duration.ofMinutes(5), String.class, () -> {
            loaderCalls.incrementAndGet();
            return "should-not-load";
        });
        assertThat(second).isEqualTo("loaded-value");
        assertThat(loaderCalls.get()).isEqualTo(1);

        // Simulated Redis outage -> fallback cleanly to loader without throwing
        when(ops.get(key)).thenThrow(new RuntimeException("Connection refused"));
        String fallback = adapter.getOrLoad(key, Duration.ofMinutes(5), String.class, () -> "db-fallback");
        assertThat(fallback).isEqualTo("db-fallback");
        assertThat(registry.counter("incidentiq.cache.operations", "outcome", "fallback", "category", "project_metadata").count())
                .isGreaterThanOrEqualTo(1.0);

        adapter.evict(key);
        verify(redis).delete(key);

        AtomicBoolean evicted = new AtomicBoolean(false);
        PostCommitCacheInvalidation.afterCommit(() -> evicted.set(true));
        assertThat(evicted).isTrue();
    }

    @Test
    void rateLimiterEnforcesCategoryFallbackPoliciesWhenRedisFails() {
        StringRedisTemplate failingRedis = mock(StringRedisTemplate.class);
        when(failingRedis.execute(any(), anyList(), any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("Redis down"));

        ReliabilityProperties props = new ReliabilityProperties();
        props.setRedisEnabled(true);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC);

        RedisTokenBucketRateLimiter limiter = new RedisTokenBucketRateLimiter(
                providerOf(failingRedis), props, providerOf(registry), fixedClock);

        // AI_INVESTIGATION -> FAIL_CLOSED
        RateLimitDecision aiDecision = limiter.consume(RateLimitCategory.AI_INVESTIGATION, "user:1");
        assertThat(aiDecision.allowed()).isFalse();
        assertThat(aiDecision.fallbackUsed()).isTrue();
        assertThat(aiDecision.source()).isEqualTo("redis_unavailable_fail_closed");

        // LOGIN -> CONSERVATIVE_LOCAL (half capacity)
        TokenBucketPolicy smallPolicy = TokenBucketPolicy.perWindow(RateLimitCategory.LOGIN, 4, Duration.ofMinutes(15));
        assertThat(limiter.consume(RateLimitCategory.LOGIN, smallPolicy, "ip:1", 1).allowed()).isTrue();
        assertThat(limiter.consume(RateLimitCategory.LOGIN, smallPolicy, "ip:1", 1).allowed()).isTrue();
        RateLimitDecision thirdConservative = limiter.consume(RateLimitCategory.LOGIN, smallPolicy, "ip:1", 1);
        assertThat(thirdConservative.allowed()).isFalse();
        assertThat(thirdConservative.fallbackUsed()).isTrue();
        assertThat(limiter.isDistributedBackendHealthy()).isFalse();
    }

    @Test
    void rateLimiterExecutesLuaTokenBucketWhenRedisHealthy() {
        StringRedisTemplate healthyRedis = mock(StringRedisTemplate.class);
        when(healthyRedis.execute(any(), anyList(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(1L, 9L, 0L))
                .thenReturn(List.of(0L, 0L, 12L));

        ReliabilityProperties props = new ReliabilityProperties();
        props.setRedisEnabled(true);
        RedisTokenBucketRateLimiter limiter = new RedisTokenBucketRateLimiter(
                providerOf(healthyRedis), props, providerOf(null), Clock.systemUTC());

        RateLimitDecision ok = limiter.consume(RateLimitCategory.MANAGEMENT_API, "user:abc");
        RateLimitDecision denied = limiter.consume(RateLimitCategory.MANAGEMENT_API, "user:abc");
        assertThat(ok.allowed()).isTrue();
        assertThat(ok.remainingTokens()).isEqualTo(9L);
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfterSeconds()).isEqualTo(12L);
    }

    @Test
    void trustedProxyResolverPreventsXForwardedForSpoofingFromUntrustedRemotePeers() {
        ReliabilityProperties props = new ReliabilityProperties();
        props.setTrustedProxies(List.of("10.0.0.0/8", "127.0.0.1"));
        TrustedProxyClientIpResolver resolver = new TrustedProxyClientIpResolver(props);

        // Untrusted remote IP trying to spoof X-Forwarded-For -> ignored!
        String untrusted = resolver.resolveClientIp("203.0.113.45", "198.51.100.2, 10.1.2.3", null);
        assertThat(untrusted).isEqualTo("203.0.113.45");

        // Trusted proxy chain -> walks right-to-left skipping trusted hops
        String behindProxy = resolver.resolveClientIp("10.24.5.10", "198.51.100.99, 10.1.0.5", null);
        assertThat(behindProxy).isEqualTo("198.51.100.99");
    }

    @Test
    void distributedAdvisoryLockPreventsConcurrentAcquisitionInLocalMode() {
        ReliabilityProperties props = new ReliabilityProperties();
        props.setRedisEnabled(false);
        RedisDistributedLockAdapter locks = new RedisDistributedLockAdapter(providerOf(null), props);

        var first = locks.tryAcquire("outbox-maintenance", Duration.ofSeconds(30));
        var second = locks.tryAcquire("outbox-maintenance", Duration.ofSeconds(30));
        assertThat(first).isPresent();
        assertThat(second).isEmpty();

        locks.release(first.get());
        assertThat(locks.tryAcquire("outbox-maintenance", Duration.ofSeconds(30))).isPresent();
    }

    private static <T> ObjectProvider<T> providerOf(T instance) {
        return new ObjectProvider<>() {
            @Override public T getObject(Object... args) { return instance; }
            @Override public T getIfAvailable() { return instance; }
            @Override public T getIfUnique() { return instance; }
            @Override public T getObject() { return instance; }
        };
    }
}
