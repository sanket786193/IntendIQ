package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.ResourceNotFoundException;

public class LogNotFoundException extends ResourceNotFoundException {

    public LogNotFoundException(String message) {
        super(message);
    }
}
