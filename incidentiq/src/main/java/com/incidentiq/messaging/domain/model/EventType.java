package com.incidentiq.messaging.domain.model;

import java.util.Locale;

public enum EventType {
    LOG_INGESTED,
    INCIDENT_DETECTED;

    public static EventType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        return EventType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
