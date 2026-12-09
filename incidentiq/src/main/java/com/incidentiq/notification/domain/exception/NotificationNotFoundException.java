package com.incidentiq.notification.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class NotificationNotFoundException extends NotificationException {

    public NotificationNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
