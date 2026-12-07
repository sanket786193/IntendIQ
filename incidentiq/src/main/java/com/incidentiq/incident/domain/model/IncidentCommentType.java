package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum IncidentCommentType {
    COMMENT,
    INVESTIGATION_NOTE,
    MITIGATION_NOTE,
    RESOLUTION_NOTE;

    public static IncidentCommentType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentInputException("Comment type must not be blank");
        }
        try {
            return IncidentCommentType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported incident comment type: " + raw);
        }
    }
}
