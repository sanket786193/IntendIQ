package com.incidentiq.analysis.infrastructure.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitFeedbackRequest(
        @NotBlank(message = "feedbackType is required") String feedbackType,
        @Min(1) @Max(5) Integer rating,
        @Size(max = 100) String rejectedHypothesisId,
        @Size(max = 2000) String comments
) {
}
