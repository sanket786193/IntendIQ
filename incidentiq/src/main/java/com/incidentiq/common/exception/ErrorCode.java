package com.incidentiq.common.exception;

/**
 * Application-wide standardized error codes mapped to HTTP status codes at the web boundary.
 */
public enum ErrorCode {
    VALIDATION_ERROR,
    INVALID_CREDENTIALS,
    DUPLICATE_EMAIL,
    INVALID_REFRESH_TOKEN,
    REFRESH_TOKEN_EXPIRED,
    ACCOUNT_DISABLED,
    ACCOUNT_LOCKED,
    INVALID_PASSWORD,
    RESOURCE_NOT_FOUND,
    UNAUTHORIZED,
    ACCESS_DENIED,
    RATE_LIMIT_EXCEEDED,
    CONFLICT,
    PAYLOAD_TOO_LARGE,
    SERVICE_UNAVAILABLE,
    INTERNAL_ERROR
}
