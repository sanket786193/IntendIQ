package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum KnowledgeSourceType {
    API_TEXT,
    FILE_UPLOAD,
    INCIDENT_LIFECYCLE,
    INCIDENT_POSTMORTEM,
    RUNBOOK_CATALOG;

    public static KnowledgeSourceType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRagInputException("sourceType must not be blank");
        }
        try {
            return KnowledgeSourceType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported sourceType: " + raw);
        }
    }
}
