package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class ProjectArchivedException extends IncidentIqException {

    public ProjectArchivedException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
