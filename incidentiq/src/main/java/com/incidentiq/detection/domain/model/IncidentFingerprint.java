package com.incidentiq.detection.domain.model;

import java.util.Objects;

public record IncidentFingerprint(String value, int version) {

    public static final int CURRENT_VERSION = 1;

    public IncidentFingerprint {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("fingerprint value must not be blank");
        }
        if (version < 1) {
            throw new IllegalArgumentException("fingerprint version must be >= 1");
        }
        Objects.requireNonNull(value);
    }
}
