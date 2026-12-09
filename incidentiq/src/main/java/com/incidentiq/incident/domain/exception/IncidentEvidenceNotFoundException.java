package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IncidentEvidenceNotFoundException extends IncidentException {
    public IncidentEvidenceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
