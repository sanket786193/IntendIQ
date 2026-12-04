package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class DuplicateProjectException extends IncidentIqException {

    public DuplicateProjectException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
