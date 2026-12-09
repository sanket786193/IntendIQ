package com.incidentiq.reliability;

import com.incidentiq.KafkaTestcontainersConfiguration;
import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.RedisTestcontainersConfiguration;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.port.DistributedLockPort;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.application.port.RealtimeCrossInstanceBusPort;
import com.incidentiq.reliability.application.port.RealtimeCrossInstanceBusPort.RealtimeFanOutMessage;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full Docker-backed Testcontainers verification against PostgreSQL 16 + pgvector + Redis 7.4:
 * exercises real Redis Lua token buckets, cache-aside single-flight + eviction,
 * Redis advisory SET NX locks, and Redis Pub/Sub cross-instance SSE fan-out.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainersConfiguration.class, KafkaTestcontainersConfiguration.class, RedisTestcontainersConfiguration.class})
@TestPropertySource(properties = {
        "incidentiq.reliability.redis-enabled=true",
        "incidentiq.reliability.cache.enabled=true"
})
class ReliabilityRedisPostgresKafkaIntegrationTest {

    @Autowired
    private DistributedCachePort cachePort;

    @Autowired
    private DistributedRateLimiterPort rateLimiterPort;

    @Autowired
    private DistributedLockPort lockPort;

    @Autowired
    private RealtimeCrossInstanceBusPort pubSubBus;

    @Test
    void exercisesRealRedisCacheRateLimiterLockAndPubSub() throws Exception {
        assertThat(cachePort.isHealthy()).isTrue();
        assertThat(rateLimiterPort.isDistributedBackendHealthy()).isTrue();

        UUID projectId = UUID.randomUUID();
        String cacheKey = CacheKeyBuilder.projectMetadata(projectId);
        AtomicInteger loads = new AtomicInteger();

        String first = cachePort.getOrLoad(cacheKey, Duration.ofSeconds(30), String.class, () -> {
            loads.incrementAndGet();
            return "redis-cached-project";
        });
        String second = cachePort.getOrLoad(cacheKey, Duration.ofSeconds(30), String.class, () -> {
            loads.incrementAndGet();
            return "should-not-reload";
        });
        assertThat(first).isEqualTo("redis-cached-project");
        assertThat(second).isEqualTo("redis-cached-project");
        assertThat(loads.get()).isEqualTo(1);

        cachePort.evict(cacheKey);
        assertThat(cachePort.get(cacheKey, String.class)).isEmpty();

        TokenBucketPolicy strictPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.MANAGEMENT_API, 2, Duration.ofMinutes(1));
        String rlKey = "it:" + UUID.randomUUID();
        RateLimitDecision d1 = rateLimiterPort.consume(RateLimitCategory.MANAGEMENT_API, strictPolicy, rlKey, 1L);
        RateLimitDecision d2 = rateLimiterPort.consume(RateLimitCategory.MANAGEMENT_API, strictPolicy, rlKey, 1L);
        RateLimitDecision d3 = rateLimiterPort.consume(RateLimitCategory.MANAGEMENT_API, strictPolicy, rlKey, 1L);
        assertThat(d1.allowed()).isTrue();
        assertThat(d2.allowed()).isTrue();
        assertThat(d3.allowed()).isFalse();

        var lock = lockPort.tryAcquire("it-lock-" + UUID.randomUUID(), Duration.ofSeconds(10));
        assertThat(lock).isPresent();
        assertThat(lockPort.tryAcquire(lock.get().key().replace("incidentiq:v1:lock:", ""), Duration.ofSeconds(10))).isEmpty();
        lockPort.release(lock.get());

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RealtimeFanOutMessage> received = new AtomicReference<>();
        try (AutoCloseable sub = pubSubBus.subscribe(msg -> {
            if (projectId.equals(msg.projectId())) {
                received.set(msg);
                latch.countDown();
            }
        })) {
            pubSubBus.publish(new RealtimeFanOutMessage(projectId, "INCIDENT_CREATED", "{\"ok\":true}", "inst-a"));
            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(received.get().eventType()).isEqualTo("INCIDENT_CREATED");
        }
    }
}
