package com.incidentiq.common.exception;

/**
 * Thrown when an optimistic locking conflict or concurrent state modification occurs.
 */
public class ConcurrentResourceModificationException extends IncidentIqException {

    public ConcurrentResourceModificationException(String message, Throwable cause) {
        super(ErrorCode.CONFLICT, message, cause);
    }

    public ConcurrentResourceModificationException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
