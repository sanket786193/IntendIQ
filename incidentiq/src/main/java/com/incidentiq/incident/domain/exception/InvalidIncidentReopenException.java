package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentReopenException extends IncidentException {
    public InvalidIncidentReopenException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
