package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IncidentAlreadyResolvedException extends IncidentException {
    public IncidentAlreadyResolvedException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
