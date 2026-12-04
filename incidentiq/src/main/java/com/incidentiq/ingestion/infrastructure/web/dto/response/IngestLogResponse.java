package com.incidentiq.ingestion.infrastructure.web.dto.response;

import com.incidentiq.ingestion.application.result.IngestLogResult;
import java.time.Instant;
import java.util.UUID;

public record IngestLogResponse(
        String eventId,
        UUID logId,
        IngestLogResult.Status status,
        Instant ingestedAt
) {
    public static IngestLogResponse from(IngestLogResult result) {
        return new IngestLogResponse(
                result.eventId(),
                result.logId(),
                result.status(),
                result.ingestedAt()
        );
    }
}
