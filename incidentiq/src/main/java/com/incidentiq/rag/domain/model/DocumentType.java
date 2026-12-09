package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum DocumentType {
    HISTORICAL_INCIDENT,
    INCIDENT_RESOLUTION,
    POSTMORTEM,
    RUNBOOK,
    TECHNICAL_DOCUMENT,
    TROUBLESHOOTING_GUIDE,
    MANUAL_KNOWLEDGE;

    public boolean isHistoricalIncidentFamily() {
        return this == HISTORICAL_INCIDENT || this == INCIDENT_RESOLUTION || this == POSTMORTEM;
    }

    public String citationPrefix() {
        return isHistoricalIncidentFamily() ? "H" : "K";
    }

    public static DocumentType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRagInputException("documentType must not be blank");
        }
        try {
            return DocumentType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported documentType: " + raw);
        }
    }
}
