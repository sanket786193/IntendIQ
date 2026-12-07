package com.incidentiq.analysis.domain.model;

import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import java.util.Locale;

public enum LlmProvider {
    OPENAI,
    OLLAMA,
    TEST;

    public static LlmProvider fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidAnalysisInputException("LLM provider must not be blank");
        }
        try {
            return LlmProvider.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidAnalysisInputException("Unsupported LLM provider: " + raw);
        }
    }
}
