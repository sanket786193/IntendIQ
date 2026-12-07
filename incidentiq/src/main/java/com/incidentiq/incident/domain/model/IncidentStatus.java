package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum IncidentStatus {
    OPEN,
    ACKNOWLEDGED,
    INVESTIGATING,
    MITIGATED,
    RESOLVED,
    MERGED;

    public static IncidentStatus fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentInputException("Incident status must not be blank");
        }
        try {
            return IncidentStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported incident status: " + raw);
        }
    }

    public boolean isActiveOperational() {
        return this != RESOLVED && this != MERGED;
    }
}
