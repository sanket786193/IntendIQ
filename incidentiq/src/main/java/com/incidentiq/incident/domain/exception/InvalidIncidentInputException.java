package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentInputException extends IncidentException {
    public InvalidIncidentInputException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
