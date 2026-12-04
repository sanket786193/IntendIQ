package com.incidentiq.common.exception;

/**
 * Thrown when an authentication or token-refresh rate limit is exceeded.
 */
public class RateLimitExceededException extends IncidentIqException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message);
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
