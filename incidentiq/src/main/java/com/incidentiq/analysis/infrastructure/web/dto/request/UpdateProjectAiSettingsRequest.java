package com.incidentiq.analysis.infrastructure.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record UpdateProjectAiSettingsRequest(
        Boolean aiEnabled,
        Boolean autoAnalysisEnabled,
        Set<String> eligibleSeverities,
        String preferredProvider,
        @Size(max = 150) String preferredModel,
        @Min(1000) Long monthlyTokenBudget,
        @Min(1) @Max(5000) Integer maxJobsPerDay
) {
}
