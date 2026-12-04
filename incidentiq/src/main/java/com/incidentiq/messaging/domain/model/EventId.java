package com.incidentiq.messaging.domain.model;

import java.util.Objects;
import java.util.UUID;

public record EventId(UUID value) {

    public EventId {
        Objects.requireNonNull(value, "eventId must not be null");
    }

    public static EventId random() {
        return new EventId(UUID.randomUUID());
    }

    public static EventId of(UUID value) {
        return new EventId(value);
    }

    public static EventId fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("eventId string must not be blank");
        }
        return new EventId(UUID.fromString(raw.trim()));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
