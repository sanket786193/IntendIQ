package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class NonRetryableEventException extends MessagingException {

    private final String classification;

    public NonRetryableEventException(String classification, String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
        this.classification = classification;
    }

    public NonRetryableEventException(String classification, String message, Throwable cause) {
        super(ErrorCode.VALIDATION_ERROR, message, cause);
        this.classification = classification;
    }

    public String getClassification() {
        return classification;
    }
}
