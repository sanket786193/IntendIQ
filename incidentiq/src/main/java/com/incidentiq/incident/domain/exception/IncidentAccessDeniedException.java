package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IncidentAccessDeniedException extends IncidentException {
    public IncidentAccessDeniedException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }
}
