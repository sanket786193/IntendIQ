package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record ProjectAiSettingsResponse(
        UUID projectId,
        boolean aiEnabled,
        boolean autoAnalysisEnabled,
        Set<String> eligibleSeverities,
        String preferredProvider,
        String preferredModel,
        Long monthlyTokenBudget,
        int maxJobsPerDay,
        Instant updatedAt,
        long version
) {
    public static ProjectAiSettingsResponse from(ProjectAiSettings s) {
        return new ProjectAiSettingsResponse(
                s.projectId(),
                s.aiEnabled(),
                s.autoAnalysisEnabled(),
                s.eligibleSeverities(),
                s.preferredProvider() != null ? s.preferredProvider().name() : null,
                s.preferredModel(),
                s.monthlyTokenBudget(),
                s.maxJobsPerDay(),
                s.updatedAt(),
                s.version()
        );
    }
}
