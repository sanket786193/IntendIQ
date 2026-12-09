package com.incidentiq.reliability.domain;

public record RateLimitDecision(
        boolean allowed,
        long remainingTokens,
        long retryAfterSeconds,
        boolean fallbackUsed,
        String source
) {
    public static RateLimitDecision permit(long remaining, boolean fallbackUsed, String source) {
        return new RateLimitDecision(true, Math.max(0L, remaining), 0L, fallbackUsed, source);
    }

    public static RateLimitDecision reject(long retryAfterSeconds, boolean fallbackUsed, String source) {
        return new RateLimitDecision(false, 0L, Math.max(1L, retryAfterSeconds), fallbackUsed, source);
    }
}
