package com.incidentiq.messaging.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class EventReplayException extends MessagingException {

    public EventReplayException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
