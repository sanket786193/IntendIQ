package com.incidentiq.analysis.application.command;

import com.incidentiq.analysis.domain.model.FeedbackType;
import java.util.UUID;

public record SubmitFeedbackCommand(
        UUID projectId,
        UUID incidentId,
        UUID analysisId,
        UUID actingUserId,
        FeedbackType feedbackType,
        Integer rating,
        String rejectedHypothesisId,
        String comments
) {
}
