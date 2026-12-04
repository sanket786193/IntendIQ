package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class RetryableEventProcessingException extends MessagingException {

    public RetryableEventProcessingException(String message, Throwable cause) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
    }

    public RetryableEventProcessingException(String message) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message);
    }
}
