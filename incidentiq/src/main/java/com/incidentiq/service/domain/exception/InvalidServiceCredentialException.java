package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidServiceCredentialException extends IncidentIqException {

    public InvalidServiceCredentialException(String message) {
        super(ErrorCode.UNAUTHORIZED, message);
    }
}
