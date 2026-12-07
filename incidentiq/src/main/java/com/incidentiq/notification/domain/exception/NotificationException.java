package com.incidentiq.notification.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class NotificationException extends IncidentIqException {

    public NotificationException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public NotificationException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
