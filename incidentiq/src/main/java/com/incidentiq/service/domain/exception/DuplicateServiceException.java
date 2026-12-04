package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class DuplicateServiceException extends IncidentIqException {

    public DuplicateServiceException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
