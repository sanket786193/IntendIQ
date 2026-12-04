package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidProjectInputException extends IncidentIqException {

    public InvalidProjectInputException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
