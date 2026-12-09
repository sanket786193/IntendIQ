package com.incidentiq.analysis.domain.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record ProjectAiSettings(
        UUID projectId,
        boolean aiEnabled,
        boolean autoAnalysisEnabled,
        Set<String> eligibleSeverities,
        LlmProvider preferredProvider,
        String preferredModel,
        Long monthlyTokenBudget,
        int maxJobsPerDay,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public ProjectAiSettings {
        eligibleSeverities = eligibleSeverities == null ? Set.of("HIGH", "CRITICAL") : Set.copyOf(eligibleSeverities);
    }

    public boolean isSeverityEligible(String severity) {
        if (severity == null || eligibleSeverities.isEmpty()) {
            return false;
        }
        return eligibleSeverities.contains(severity.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
