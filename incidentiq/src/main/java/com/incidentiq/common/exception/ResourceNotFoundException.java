package com.incidentiq.common.exception;

/**
 * Thrown when a requested domain resource cannot be located.
 */
public class ResourceNotFoundException extends IncidentIqException {

    public ResourceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
