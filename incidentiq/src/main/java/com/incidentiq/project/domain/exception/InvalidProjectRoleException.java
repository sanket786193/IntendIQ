package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidProjectRoleException extends IncidentIqException {

    public InvalidProjectRoleException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
