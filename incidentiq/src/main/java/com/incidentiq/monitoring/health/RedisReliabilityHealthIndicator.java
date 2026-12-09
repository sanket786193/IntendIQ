package com.incidentiq.monitoring.health;

import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Surfaces Redis availability and degraded fallback mode in Actuator health details
 * without taking down core PostgreSQL readiness when Redis is temporarily unavailable.
 */
@Component("redisReliability")
public class RedisReliabilityHealthIndicator implements HealthIndicator {

    private final ReliabilityProperties properties;
    private final ObjectProvider<DistributedCachePort> cachePortProvider;
    private final ObjectProvider<DistributedRateLimiterPort> rateLimiterProvider;

    public RedisReliabilityHealthIndicator(
            ReliabilityProperties properties,
            ObjectProvider<DistributedCachePort> cachePortProvider,
            ObjectProvider<DistributedRateLimiterPort> rateLimiterProvider
    ) {
        this.properties = properties;
        this.cachePortProvider = cachePortProvider;
        this.rateLimiterProvider = rateLimiterProvider;
    }

    @Override
    public Health health() {
        if (!properties.isRedisEnabled()) {
            return Health.up()
                    .withDetail("redisMode", "DISABLED_LOCAL_MODE")
                    .withDetail("cacheEnabled", false)
                    .withDetail("rateLimiterMode", "LOCAL_IN_MEMORY")
                    .build();
        }
        DistributedCachePort cache = cachePortProvider.getIfAvailable();
        DistributedRateLimiterPort limiter = rateLimiterProvider.getIfAvailable();
        boolean cacheHealthy = cache == null || cache.isHealthy();
        boolean rlHealthy = limiter == null || limiter.isDistributedBackendHealthy();
        String status = (cacheHealthy && rlHealthy) ? "HEALTHY" : "DEGRADED_FALLBACK_ACTIVE";

        return Health.up()
                .withDetail("redisMode", status)
                .withDetail("cacheHealthy", cacheHealthy)
                .withDetail("rateLimiterHealthy", rlHealthy)
                .build();
    }
}
