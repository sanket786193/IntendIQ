package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.domain.model.IncidentEvidence;
import java.time.Instant;
import java.util.UUID;

public record IncidentEvidenceResponse(
        UUID id,
        UUID incidentId,
        String evidenceType,
        String sourceResourceId,
        String sanitizedSummary,
        Instant sourceTimestamp,
        UUID associatedBy,
        Instant associatedAt
) {
    public static IncidentEvidenceResponse from(IncidentEvidence e) {
        return new IncidentEvidenceResponse(
                e.id(), e.incidentId(), e.evidenceType().name(), e.sourceResourceId(),
                e.sanitizedSummary(), e.sourceTimestamp(), e.associatedBy(), e.associatedAt()
        );
    }
}
