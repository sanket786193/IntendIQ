package com.incidentiq.reliability.domain;

import java.time.Duration;

public record CircuitBreakerPolicy(
        String name,
        int slidingWindowSize,
        int minimumNumberOfCalls,
        double failureRateThresholdPercent,
        Duration openWaitDuration,
        int permittedHalfOpenCalls
) {
    public CircuitBreakerPolicy {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("CircuitBreaker name required");
        }
        if (slidingWindowSize < 2) {
            throw new IllegalArgumentException("slidingWindowSize must be >= 2");
        }
        if (minimumNumberOfCalls < 1) {
            throw new IllegalArgumentException("minimumNumberOfCalls must be >= 1");
        }
        if (failureRateThresholdPercent <= 0 || failureRateThresholdPercent > 100) {
            throw new IllegalArgumentException("failureRateThresholdPercent must be (0, 100]");
        }
        if (permittedHalfOpenCalls < 1) {
            throw new IllegalArgumentException("permittedHalfOpenCalls must be >= 1");
        }
    }
}
