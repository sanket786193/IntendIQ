package com.incidentiq.analysis.domain.model;

import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import java.time.Instant;
import java.util.UUID;

public record AnalysisFeedback(
        UUID id,
        UUID analysisId,
        UUID projectId,
        UUID reviewerUserId,
        FeedbackType feedbackType,
        Integer rating,
        String rejectedHypothesisId,
        String comments,
        Instant createdAt,
        Instant updatedAt
) {
    public AnalysisFeedback {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new InvalidAnalysisInputException("rating must be between 1 and 5");
        }
    }
}
