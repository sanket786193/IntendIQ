package com.incidentiq.ingestion.domain.exception;

public class InvalidLogTimestampException extends InvalidLogEventException {

    public InvalidLogTimestampException(String message) {
        super("INVALID_TIMESTAMP", message);
    }
}
