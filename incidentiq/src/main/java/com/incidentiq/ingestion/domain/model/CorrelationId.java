package com.incidentiq.ingestion.domain.model;

import com.incidentiq.ingestion.domain.exception.InvalidTraceContextException;

public record CorrelationId(String value) {

    public static final int MAX_LENGTH = 128;

    public CorrelationId {
        if (value == null || value.isBlank()) {
            throw new InvalidTraceContextException("correlationId must not be blank when provided");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new InvalidTraceContextException("correlationId must not exceed " + MAX_LENGTH + " characters");
        }
        value = trimmed;
    }

    public static CorrelationId ofNullable(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return new CorrelationId(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}
