package com.incidentiq.reliability.domain;

import java.time.Duration;

/**
 * Authoritative distributed rate-limiting categories and their Redis-failure fallback behavior.
 */
public enum RateLimitCategory {
    LOGIN("login", 20, Duration.ofMinutes(15), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    REGISTRATION("registration", 5, Duration.ofHours(1), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    TOKEN_REFRESH("token_refresh", 30, Duration.ofMinutes(15), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    LOG_INGESTION("log_ingestion", 60, Duration.ofMinutes(1), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    LOG_BATCH_EVENTS("log_batch_events", 10_000, Duration.ofMinutes(1), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    MANAGEMENT_API("management_api", 120, Duration.ofMinutes(1), FailureFallbackPolicy.BOUNDED_LOCAL),
    AI_INVESTIGATION("ai_investigation", 10, Duration.ofHours(1), FailureFallbackPolicy.FAIL_CLOSED),
    KNOWLEDGE_UPLOAD("knowledge_upload", 20, Duration.ofHours(1), FailureFallbackPolicy.FAIL_CLOSED),
    RULE_SIMULATION("rule_simulation", 10, Duration.ofHours(1), FailureFallbackPolicy.CONSERVATIVE_LOCAL),
    INTEGRATION_TEST("integration_test", 5, Duration.ofHours(1), FailureFallbackPolicy.FAIL_CLOSED),
    SSE_CONNECTION("sse_connection", 5, Duration.ofMinutes(1), FailureFallbackPolicy.CONSERVATIVE_LOCAL);

    public enum FailureFallbackPolicy {
        /** Reject expensive/security-critical actions cleanly with 429/503 when distributed quota store is down. */
        FAIL_CLOSED,
        /** Enforce a tight local per-instance token limit (fraction of distributed budget). */
        CONSERVATIVE_LOCAL,
        /** Fall back to standard bounded local per-instance bucket for safe authorized reads. */
        BOUNDED_LOCAL
    }

    private final String keyPrefix;
    private final long defaultCapacity;
    private final Duration defaultWindow;
    private final FailureFallbackPolicy failureFallbackPolicy;

    RateLimitCategory(String keyPrefix, long defaultCapacity, Duration defaultWindow, FailureFallbackPolicy failureFallbackPolicy) {
        this.keyPrefix = keyPrefix;
        this.defaultCapacity = defaultCapacity;
        this.defaultWindow = defaultWindow;
        this.failureFallbackPolicy = failureFallbackPolicy;
    }

    public String keyPrefix() {
        return keyPrefix;
    }

    public long defaultCapacity() {
        return defaultCapacity;
    }

    public Duration defaultWindow() {
        return defaultWindow;
    }

    public FailureFallbackPolicy failureFallbackPolicy() {
        return failureFallbackPolicy;
    }

    public TokenBucketPolicy defaultPolicy() {
        return TokenBucketPolicy.perWindow(this, defaultCapacity, defaultWindow);
    }
}
