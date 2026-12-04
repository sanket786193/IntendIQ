package com.incidentiq.user.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidEmailException extends IncidentIqException {

    public InvalidEmailException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
