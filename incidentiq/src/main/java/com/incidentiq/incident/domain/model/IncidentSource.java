package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum IncidentSource {
    AUTOMATIC,
    MANUAL;

    public static IncidentSource fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentInputException("Incident source must not be blank");
        }
        try {
            return IncidentSource.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported incident source: " + raw);
        }
    }
}
