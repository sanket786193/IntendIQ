package com.incidentiq.analysis.domain.model;

import java.time.Instant;
import java.util.UUID;

public record EvidenceReference(
        UUID id,
        UUID jobId,
        String evidenceIdentifier,
        String evidenceType,
        String sourceResourceId,
        String sanitizedSummary,
        Instant sourceTimestamp,
        Instant createdAt
) {
}
