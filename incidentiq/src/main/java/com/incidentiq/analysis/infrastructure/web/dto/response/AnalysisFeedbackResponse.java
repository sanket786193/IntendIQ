package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import java.time.Instant;
import java.util.UUID;

public record AnalysisFeedbackResponse(
        UUID id,
        UUID analysisId,
        UUID reviewerUserId,
        String feedbackType,
        Integer rating,
        String rejectedHypothesisId,
        String comments,
        Instant createdAt
) {
    public static AnalysisFeedbackResponse from(AnalysisFeedback f) {
        return new AnalysisFeedbackResponse(
                f.id(),
                f.analysisId(),
                f.reviewerUserId(),
                f.feedbackType().name(),
                f.rating(),
                f.rejectedHypothesisId(),
                f.comments(),
                f.createdAt()
        );
    }
}
