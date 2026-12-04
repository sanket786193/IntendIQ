package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import java.util.Locale;

public enum IncidentSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static IncidentSeverity fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidDetectionRuleException("Severity must not be blank");
        }
        try {
            return IncidentSeverity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidDetectionRuleException("Unsupported incident severity: " + raw);
        }
    }

    public IncidentSeverity escalateOneLevel() {
        return switch (this) {
            case LOW -> MEDIUM;
            case MEDIUM -> HIGH;
            case HIGH, CRITICAL -> CRITICAL;
        };
    }
}
