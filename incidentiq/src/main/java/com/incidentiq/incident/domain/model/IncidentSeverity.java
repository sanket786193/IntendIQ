package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentSeverityException;
import java.util.Locale;

public enum IncidentSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static IncidentSeverity fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentSeverityException("Incident severity must not be blank");
        }
        try {
            return IncidentSeverity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentSeverityException("Unsupported incident severity: " + raw);
        }
    }
}
