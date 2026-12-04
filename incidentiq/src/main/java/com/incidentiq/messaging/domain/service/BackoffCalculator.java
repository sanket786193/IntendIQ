package com.incidentiq.messaging.domain.service;

import java.time.Duration;

/**
 * Pure exponential backoff calculator with bounded jitter for outbox retries.
 */
public final class BackoffCalculator {

    private static final double MIN_JITTER = 0.85;
    private static final double MAX_JITTER = 1.15;

    private BackoffCalculator() {
    }

    /**
     * Computes delay for a 1-based failed attempt number.
     *
     * @param attemptNumber 1 for first failure, 2 for second failure, etc.
     * @param initialBackoff base delay
     * @param maxBackoff ceiling before jitter
     * @param randomUnit value in [0.0, 1.0) used for jitter
     * @return clamped backoff duration
     */
    public static Duration exponentialWithJitter(
            int attemptNumber,
            Duration initialBackoff,
            Duration maxBackoff,
            double randomUnit
    ) {
        int exponent = Math.max(0, Math.min(attemptNumber - 1, 20));
        long initialMs = Math.max(1L, initialBackoff.toMillis());
        long maxMs = Math.max(initialMs, maxBackoff.toMillis());
        double multiplier = Math.pow(2.0, exponent);
        long rawMs = multiplier >= (double) maxMs / initialMs
                ? maxMs
                : Math.min(maxMs, (long) (initialMs * multiplier));

        double clampedRandom = Math.max(0.0, Math.min(1.0, randomUnit));
        double jitterFactor = MIN_JITTER + clampedRandom * (MAX_JITTER - MIN_JITTER);
        long finalMs = Math.max(1L, Math.min(maxMs, Math.round(rawMs * jitterFactor)));
        return Duration.ofMillis(finalMs);
    }
}
