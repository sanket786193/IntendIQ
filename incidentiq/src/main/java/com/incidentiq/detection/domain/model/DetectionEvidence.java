package com.incidentiq.detection.domain.model;

import java.time.Instant;
import java.util.UUID;

public record DetectionEvidence(
        UUID id,
        UUID candidateId,
        UUID sourceLogId,
        String sourceEventId,
        String evidenceType,
        String sanitizedSummary,
        Instant occurredAt,
        Instant createdAt
) {
}
