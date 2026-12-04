package com.incidentiq.ingestion.domain.event;

import java.time.Instant;
import java.util.UUID;

public record LogEventIngested(
        UUID logId,
        String eventId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String level,
        Instant occurredAt,
        Instant ingestedAt
) {
}
