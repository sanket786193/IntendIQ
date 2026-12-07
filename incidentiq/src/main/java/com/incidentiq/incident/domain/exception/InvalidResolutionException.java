package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidResolutionException extends IncidentException {
    public InvalidResolutionException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
