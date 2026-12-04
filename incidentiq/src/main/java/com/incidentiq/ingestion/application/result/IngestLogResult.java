package com.incidentiq.ingestion.application.result;

import java.time.Instant;
import java.util.UUID;

public record IngestLogResult(
        String eventId,
        UUID logId,
        Status status,
        Instant ingestedAt
) {
    public enum Status {
        INGESTED,
        DUPLICATE
    }
}
