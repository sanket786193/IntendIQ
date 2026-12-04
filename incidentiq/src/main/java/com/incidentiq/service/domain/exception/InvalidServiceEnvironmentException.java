package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidServiceEnvironmentException extends IncidentIqException {

    public InvalidServiceEnvironmentException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
