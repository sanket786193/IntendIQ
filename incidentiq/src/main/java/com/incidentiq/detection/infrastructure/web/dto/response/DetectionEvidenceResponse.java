package com.incidentiq.detection.infrastructure.web.dto.response;

import com.incidentiq.detection.domain.model.DetectionEvidence;
import java.time.Instant;
import java.util.UUID;

public record DetectionEvidenceResponse(
        UUID id,
        UUID candidateId,
        UUID sourceLogId,
        String sourceEventId,
        String evidenceType,
        String sanitizedSummary,
        Instant occurredAt,
        Instant createdAt
) {
    public static DetectionEvidenceResponse from(DetectionEvidence e) {
        return new DetectionEvidenceResponse(
                e.id(), e.candidateId(), e.sourceLogId(), e.sourceEventId(),
                e.evidenceType(), e.sanitizedSummary(), e.occurredAt(), e.createdAt()
        );
    }
}
