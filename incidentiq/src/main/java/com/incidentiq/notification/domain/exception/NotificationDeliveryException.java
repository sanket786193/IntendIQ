package com.incidentiq.notification.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class NotificationDeliveryException extends NotificationException {

    private final String failureCode;
    private final boolean retryable;

    public NotificationDeliveryException(String failureCode, String message, boolean retryable) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message);
        this.failureCode = failureCode;
        this.retryable = retryable;
    }

    public NotificationDeliveryException(String failureCode, String message, boolean retryable, Throwable cause) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
        this.failureCode = failureCode;
        this.retryable = retryable;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
