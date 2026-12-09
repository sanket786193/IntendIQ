package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum EmbeddingProviderType {
    OPENAI,
    OLLAMA,
    TEST;

    public static EmbeddingProviderType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRagInputException("embeddingProvider must not be blank");
        }
        try {
            return EmbeddingProviderType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported embeddingProvider: " + raw);
        }
    }
}
