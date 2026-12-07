package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.domain.model.InvestigationJob;
import java.time.Instant;
import java.util.UUID;

public record InvestigationJobResponse(
        UUID jobId,
        UUID projectId,
        UUID incidentId,
        String triggerType,
        String investigationType,
        String status,
        String provider,
        String model,
        String promptVersion,
        int attemptCount,
        int maxAttempts,
        String failureCode,
        String sanitizedErrorSummary,
        Instant requestedAt,
        Instant startedAt,
        Instant completedAt,
        Instant failedAt,
        Instant cancelledAt,
        String statusUrl,
        long version
) {
    public static InvestigationJobResponse from(InvestigationJob j) {
        String statusUrl = "/api/v1/projects/" + j.getProjectId()
                + "/incidents/" + j.getIncidentId()
                + "/analyses/jobs/" + j.getId();
        return new InvestigationJobResponse(
                j.getId(),
                j.getProjectId(),
                j.getIncidentId(),
                j.getTriggerType().name(),
                j.getInvestigationType().name(),
                j.getStatus().name(),
                j.getProvider().name(),
                j.getModelName(),
                j.getPromptVersion(),
                j.getAttemptCount(),
                j.getMaxAttempts(),
                j.getFailureCode(),
                j.getSanitizedErrorSummary(),
                j.getCreatedAt(),
                j.getStartedAt(),
                j.getCompletedAt(),
                j.getFailedAt(),
                j.getCancelledAt(),
                statusUrl,
                j.getVersion()
        );
    }
}
