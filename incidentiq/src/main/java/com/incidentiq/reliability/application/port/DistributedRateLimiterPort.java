package com.incidentiq.reliability.application.port;

import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;

/**
 * Port for distributed token-bucket rate limiting backed by Redis with safe fallbacks.
 */
public interface DistributedRateLimiterPort {

    RateLimitDecision consume(RateLimitCategory category, TokenBucketPolicy policyOverride, String key, long cost);

    default RateLimitDecision consume(RateLimitCategory category, String key, long cost) {
        return consume(category, category.defaultPolicy(), key, cost);
    }

    default RateLimitDecision consume(RateLimitCategory category, String key) {
        return consume(category, category.defaultPolicy(), key, 1L);
    }

    boolean isDistributedBackendHealthy();
}
