package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DeadLetterPublicationException extends MessagingException {

    public DeadLetterPublicationException(String message, Throwable cause) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
    }
}
