package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class LogEventConflictException extends IncidentIqException {

    public LogEventConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
