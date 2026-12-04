package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidServiceInputException extends IncidentIqException {

    public InvalidServiceInputException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
