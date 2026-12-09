package com.incidentiq.notification.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class NotificationConflictException extends NotificationException {

    public NotificationConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
