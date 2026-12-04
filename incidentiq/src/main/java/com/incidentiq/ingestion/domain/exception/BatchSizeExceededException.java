package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class BatchSizeExceededException extends IncidentIqException {

    public BatchSizeExceededException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
