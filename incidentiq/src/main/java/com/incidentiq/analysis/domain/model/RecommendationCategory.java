package com.incidentiq.analysis.domain.model;

import java.util.Locale;

public enum RecommendationCategory {
    DIAGNOSTIC,
    MITIGATION,
    PERMANENT_FIX,
    PREVENTION;

    public static RecommendationCategory fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("category must not be blank");
        }
        return RecommendationCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
