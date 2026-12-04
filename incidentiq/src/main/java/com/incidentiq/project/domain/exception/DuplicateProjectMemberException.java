package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class DuplicateProjectMemberException extends IncidentIqException {

    public DuplicateProjectMemberException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
