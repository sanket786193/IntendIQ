package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidServiceStatusException extends IncidentIqException {

    public InvalidServiceStatusException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
