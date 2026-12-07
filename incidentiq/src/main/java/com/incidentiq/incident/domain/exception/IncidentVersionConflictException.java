package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IncidentVersionConflictException extends IncidentException {
    public IncidentVersionConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }

    public IncidentVersionConflictException(String message, Throwable cause) {
        super(ErrorCode.CONFLICT, message, cause);
    }
}
