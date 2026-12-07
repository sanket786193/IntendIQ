package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentTransitionException extends IncidentException {
    public InvalidIncidentTransitionException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
