package com.incidentiq.analysis.domain.model;

import java.util.Locale;

public enum RiskLevel {
    LOW,
    MEDIUM,
    HIGH;

    public static RiskLevel fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("riskLevel must not be blank");
        }
        return RiskLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
