package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record IncidentTimelineEntry(
        UUID id,
        UUID incidentId,
        IncidentTimelineEventType eventType,
        ActorType actorType,
        UUID actorId,
        IncidentStatus previousStatus,
        IncidentStatus newStatus,
        String summary,
        Map<String, Object> metadata,
        String correlationId,
        String dedupKey,
        Instant occurredAt,
        Instant recordedAt
) {
}
