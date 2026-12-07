package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IncidentCommentNotFoundException extends IncidentException {
    public IncidentCommentNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
