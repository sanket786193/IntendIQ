package com.incidentiq.incident.domain.event;

import java.time.Instant;
import java.util.UUID;

public record IncidentLifecycleDomainEvent(
        String eventType,
        UUID incidentId,
        String reference,
        UUID projectId,
        UUID serviceId,
        String environment,
        String severity,
        String previousSeverity,
        String status,
        String previousStatus,
        String source,
        UUID assignedTo,
        UUID previousAssignedTo,
        UUID detectionCandidateId,
        UUID detectionEpisodeId,
        UUID targetIncidentId,
        Integer reopenCount,
        String reason,
        long aggregateVersion,
        String correlationId,
        UUID causationId,
        Instant occurredAt
) {
}
