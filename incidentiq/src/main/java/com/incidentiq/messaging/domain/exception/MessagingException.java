package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public abstract class MessagingException extends IncidentIqException {

    protected MessagingException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    protected MessagingException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
