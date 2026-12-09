package com.incidentiq.analysis.application.command;

import com.incidentiq.analysis.domain.model.LlmProvider;
import java.util.Set;
import java.util.UUID;

public record UpdateProjectAiSettingsCommand(
        UUID projectId,
        UUID actingUserId,
        Boolean aiEnabled,
        Boolean autoAnalysisEnabled,
        Set<String> eligibleSeverities,
        LlmProvider preferredProvider,
        String preferredModel,
        Long monthlyTokenBudget,
        Integer maxJobsPerDay
) {
}
