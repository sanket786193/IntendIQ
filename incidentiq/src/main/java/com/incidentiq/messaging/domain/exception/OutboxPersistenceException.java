package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class OutboxPersistenceException extends MessagingException {

    public OutboxPersistenceException(String message, Throwable cause) {
        super(ErrorCode.INTERNAL_ERROR, message, cause);
    }
}
