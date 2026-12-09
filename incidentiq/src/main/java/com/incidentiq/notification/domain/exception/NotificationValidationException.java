package com.incidentiq.notification.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class NotificationValidationException extends NotificationException {

    public NotificationValidationException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
