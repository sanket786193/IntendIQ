package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidIncidentMergeException extends IncidentException {
    public InvalidIncidentMergeException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
