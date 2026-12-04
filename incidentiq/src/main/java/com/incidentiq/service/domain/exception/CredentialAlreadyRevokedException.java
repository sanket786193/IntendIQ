package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class CredentialAlreadyRevokedException extends IncidentIqException {

    public CredentialAlreadyRevokedException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
