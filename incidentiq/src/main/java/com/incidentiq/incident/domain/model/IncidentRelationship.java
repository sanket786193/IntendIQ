package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentRelationship(
        UUID sourceIncidentId,
        UUID targetIncidentId,
        IncidentRelationshipType relationshipType,
        String reason,
        UUID createdBy,
        Instant createdAt
) {
}
