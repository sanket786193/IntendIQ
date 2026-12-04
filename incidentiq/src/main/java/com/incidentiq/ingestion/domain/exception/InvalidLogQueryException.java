package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidLogQueryException extends IncidentIqException {

    public InvalidLogQueryException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
