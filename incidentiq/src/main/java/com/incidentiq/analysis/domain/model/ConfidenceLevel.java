package com.incidentiq.analysis.domain.model;

import java.util.Locale;

public enum ConfidenceLevel {
    LOW,
    MEDIUM,
    HIGH;

    public static ConfidenceLevel fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("confidence must not be blank");
        }
        return ConfidenceLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
