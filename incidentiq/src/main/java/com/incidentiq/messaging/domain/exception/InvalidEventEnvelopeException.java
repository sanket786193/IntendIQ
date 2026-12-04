package com.incidentiq.messaging.domain.exception;

public class InvalidEventEnvelopeException extends NonRetryableEventException {

    public InvalidEventEnvelopeException(String message) {
        super("INVALID_EVENT_ENVELOPE", message);
    }

    public InvalidEventEnvelopeException(String message, Throwable cause) {
        super("INVALID_EVENT_ENVELOPE", message, cause);
    }
}
