package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class ProjectAccessDeniedException extends IncidentIqException {

    public ProjectAccessDeniedException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }
}
