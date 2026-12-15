package com.incidentiq.demo.domain.model;

public class DemoWorkspaceException extends RuntimeException {

    public enum Reason {
        NOT_FOUND,
        FORBIDDEN,
        RATE_LIMITED,
        QUOTA_EXCEEDED,
        EXPIRED,
        VALIDATION
    }

    private final Reason reason;
    private final long retryAfterSeconds;

    public DemoWorkspaceException(String message, Reason reason) {
        this(message, reason, 0L);
    }

    public DemoWorkspaceException(String message, Reason reason, long retryAfterSeconds) {
        super(message);
        this.reason = reason;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Reason reason() {
        return reason;
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
