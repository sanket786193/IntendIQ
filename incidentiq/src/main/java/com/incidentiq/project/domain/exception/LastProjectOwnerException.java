package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class LastProjectOwnerException extends IncidentIqException {

    public LastProjectOwnerException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
