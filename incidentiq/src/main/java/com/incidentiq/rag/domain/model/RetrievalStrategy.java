package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum RetrievalStrategy {
    SEMANTIC,
    KEYWORD,
    HYBRID;

    public static RetrievalStrategy fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRagInputException("strategy must not be blank");
        }
        try {
            return RetrievalStrategy.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported retrieval strategy: " + raw);
        }
    }
}
