package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentAssignmentException extends IncidentException {
    public InvalidIncidentAssignmentException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
