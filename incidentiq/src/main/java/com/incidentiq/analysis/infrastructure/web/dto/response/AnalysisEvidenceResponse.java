package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.domain.model.EvidenceReference;
import java.time.Instant;
import java.util.UUID;

public record AnalysisEvidenceResponse(
        UUID id,
        String evidenceId,
        String type,
        String sourceId,
        String summary,
        Instant timestamp
) {
    public static AnalysisEvidenceResponse from(EvidenceReference e) {
        return new AnalysisEvidenceResponse(
                e.id(),
                e.evidenceIdentifier(),
                e.evidenceType(),
                e.sourceResourceId(),
                e.sanitizedSummary(),
                e.sourceTimestamp()
        );
    }
}
