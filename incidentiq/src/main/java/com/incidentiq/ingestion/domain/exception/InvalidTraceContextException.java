package com.incidentiq.ingestion.domain.exception;

public class InvalidTraceContextException extends InvalidLogEventException {

    public InvalidTraceContextException(String message) {
        super("INVALID_TRACE_CONTEXT", message);
    }
}
