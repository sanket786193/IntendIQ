package com.incidentiq.incident.application.result;

import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import java.time.Instant;
import java.util.UUID;

public record IncidentResult(
        UUID id,
        String reference,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String environment,
        String title,
        String description,
        IncidentSource source,
        IncidentStatus status,
        IncidentSeverity severity,
        IncidentSeverity originalSeverity,
        AssigneeSummary assignedTo,
        DetectionSummary detection,
        String investigationSummary,
        String suspectedCause,
        String mitigationSummary,
        UUID mergedIntoIncidentId,
        int evidenceCount,
        Instant firstObservedAt,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant investigationStartedAt,
        Instant mitigatedAt,
        Instant resolvedAt,
        Instant lastActivityAt,
        int reopenCount,
        UUID createdBy,
        Instant updatedAt,
        long version
) {
    public record AssigneeSummary(
            UUID id,
            String name
    ) {
    }

    public record DetectionSummary(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            String ruleType,
            String fingerprint,
            Double observedValue,
            Double threshold,
            Integer windowSeconds,
            Instant recoveredAt,
            String recoveryReason
    ) {
    }
}
