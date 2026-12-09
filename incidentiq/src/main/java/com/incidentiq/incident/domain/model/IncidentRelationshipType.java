package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum IncidentRelationshipType {
    RELATED_TO,
    DUPLICATE_OF;

    public static IncidentRelationshipType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentInputException("Relationship type must not be blank");
        }
        try {
            return IncidentRelationshipType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported incident relationship type: " + raw);
        }
    }
}
