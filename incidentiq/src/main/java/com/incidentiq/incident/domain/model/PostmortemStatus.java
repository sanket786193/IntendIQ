package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum PostmortemStatus {
    DRAFT,
    FINALIZED;

    public static PostmortemStatus fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return DRAFT;
        }
        try {
            return PostmortemStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported postmortem status: " + raw);
        }
    }
}
