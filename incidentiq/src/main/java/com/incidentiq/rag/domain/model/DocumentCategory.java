package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum DocumentCategory {
    DATABASE,
    CACHE,
    MESSAGING,
    NETWORK,
    AUTHENTICATION,
    APPLICATION,
    DEPLOYMENT,
    RESOURCE_EXHAUSTION,
    GENERAL;

    public static DocumentCategory fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return GENERAL;
        }
        try {
            return DocumentCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported document category: " + raw);
        }
    }
}
