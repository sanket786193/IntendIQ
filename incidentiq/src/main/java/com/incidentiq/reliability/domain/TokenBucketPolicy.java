package com.incidentiq.reliability.domain;

import java.time.Duration;
import java.util.Objects;

public record TokenBucketPolicy(
        RateLimitCategory category,
        long capacity,
        double refillTokensPerSecond,
        Duration bucketTtl
) {
    public TokenBucketPolicy {
        Objects.requireNonNull(category, "category must not be null");
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        if (refillTokensPerSecond <= 0.0) {
            throw new IllegalArgumentException("refillTokensPerSecond must be > 0");
        }
        if (bucketTtl == null || bucketTtl.isNegative() || bucketTtl.isZero()) {
            throw new IllegalArgumentException("bucketTtl must be > 0");
        }
    }

    public static TokenBucketPolicy perWindow(RateLimitCategory category, long capacity, Duration window) {
        double refillPerSec = (double) capacity / Math.max(1.0, window.toMillis() / 1000.0);
        Duration ttl = window.multipliedBy(2);
        return new TokenBucketPolicy(category, capacity, refillPerSec, ttl);
    }
}
