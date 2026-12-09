package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.domain.model.IncidentRelationship;
import java.time.Instant;
import java.util.UUID;

public record IncidentRelationshipResponse(
        UUID sourceIncidentId,
        UUID targetIncidentId,
        String relationshipType,
        String reason,
        UUID createdBy,
        Instant createdAt
) {
    public static IncidentRelationshipResponse from(IncidentRelationship r) {
        return new IncidentRelationshipResponse(
                r.sourceIncidentId(), r.targetIncidentId(), r.relationshipType().name(),
                r.reason(), r.createdBy(), r.createdAt()
        );
    }
}
