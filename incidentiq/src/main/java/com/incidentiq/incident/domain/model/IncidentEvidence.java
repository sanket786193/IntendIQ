package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentEvidence(
        UUID id,
        UUID incidentId,
        IncidentEvidenceType evidenceType,
        String sourceResourceId,
        String sanitizedSummary,
        Instant sourceTimestamp,
        UUID associatedBy,
        Instant associatedAt
) {
}
