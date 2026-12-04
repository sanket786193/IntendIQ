package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class CredentialLimitExceededException extends IncidentIqException {

    public CredentialLimitExceededException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
