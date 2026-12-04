package com.incidentiq.user.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Strongly typed, immutable identifier for a {@link User} aggregate.
 */
public record UserId(UUID value) {

    public UserId {
        Objects.requireNonNull(value, "UserId value must not be null");
    }

    public static UserId generate() {
        return new UserId(UUID.randomUUID());
    }

    public static UserId of(UUID value) {
        return new UserId(value);
    }

    public static UserId from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("UserId string must not be blank");
        }
        return new UserId(UUID.fromString(raw.trim()));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
