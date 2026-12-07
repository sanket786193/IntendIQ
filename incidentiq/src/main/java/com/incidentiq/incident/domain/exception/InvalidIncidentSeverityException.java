package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentSeverityException extends IncidentException {
    public InvalidIncidentSeverityException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
