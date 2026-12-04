package com.incidentiq.common.exception;

/**
 * Base exception for IncidentIQ domain and application failures.
 * Kept independent of HTTP/Spring Web types so domain layers stay framework-free.
 */
public abstract class IncidentIqException extends RuntimeException {

    private final ErrorCode errorCode;

    protected IncidentIqException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    protected IncidentIqException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
