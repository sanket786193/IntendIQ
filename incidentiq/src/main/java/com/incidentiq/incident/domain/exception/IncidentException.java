package com.incidentiq.incident.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public abstract class IncidentException extends IncidentIqException {

    protected IncidentException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    protected IncidentException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
