package com.incidentiq.analysis.domain.model;

import java.util.Locale;

public enum RecommendationPriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static RecommendationPriority fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("priority must not be blank");
        }
        return RecommendationPriority.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
