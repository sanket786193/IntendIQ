package com.incidentiq.ingestion.domain.exception;

public class InvalidLogLevelException extends InvalidLogEventException {

    public InvalidLogLevelException(String message) {
        super("INVALID_LOG_LEVEL", message);
    }
}
