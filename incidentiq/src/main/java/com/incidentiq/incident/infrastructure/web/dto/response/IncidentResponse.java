package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentResult.AssigneeSummary;
import com.incidentiq.incident.application.result.IncidentResult.DetectionSummary;
import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
        UUID id,
        String reference,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String environment,
        String title,
        String description,
        String source,
        String status,
        String severity,
        String originalSeverity,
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
    public static IncidentResponse from(IncidentResult r) {
        return new IncidentResponse(
                r.id(), r.reference(), r.projectId(), r.serviceId(), r.serviceName(), r.environment(),
                r.title(), r.description(), r.source().name(), r.status().name(), r.severity().name(),
                r.originalSeverity().name(), r.assignedTo(), r.detection(), r.investigationSummary(),
                r.suspectedCause(), r.mitigationSummary(), r.mergedIntoIncidentId(), r.evidenceCount(),
                r.firstObservedAt(), r.createdAt(), r.acknowledgedAt(), r.investigationStartedAt(),
                r.mitigatedAt(), r.resolvedAt(), r.lastActivityAt(), r.reopenCount(),
                r.createdBy(), r.updatedAt(), r.version()
        );
    }
}
