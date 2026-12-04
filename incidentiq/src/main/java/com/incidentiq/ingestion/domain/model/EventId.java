package com.incidentiq.ingestion.domain.model;

import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;

public record EventId(String value) {

    public static final int MAX_LENGTH = 128;

    public EventId {
        if (value == null || value.isBlank()) {
            throw new InvalidLogEventException("INVALID_EVENT_ID", "eventId must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new InvalidLogEventException("INVALID_EVENT_ID", "eventId must not exceed " + MAX_LENGTH + " characters");
        }
        value = trimmed;
    }

    public static EventId of(String raw) {
        return new EventId(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}
