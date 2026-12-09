package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.util.Locale;

public enum IncidentEvidenceType {
    LOG_EVENT,
    DETECTION_CANDIDATE,
    TRACE_REFERENCE,
    MANUAL_NOTE,
    METRIC_SNAPSHOT;

    public static IncidentEvidenceType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidIncidentInputException("Evidence type must not be blank");
        }
        try {
            return IncidentEvidenceType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException("Unsupported incident evidence type: " + raw);
        }
    }
}
