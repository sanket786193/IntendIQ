package com.incidentiq.analysis.domain.model;

import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import java.util.Locale;

public enum FeedbackType {
    HELPFUL,
    NOT_HELPFUL,
    INCORRECT_HYPOTHESIS,
    INSUFFICIENT_EVIDENCE,
    UNSAFE_RECOMMENDATION;

    public static FeedbackType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidAnalysisInputException("feedbackType must not be blank");
        }
        try {
            return FeedbackType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidAnalysisInputException("Unsupported feedbackType: " + raw);
        }
    }
}
