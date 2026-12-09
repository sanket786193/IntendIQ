package com.incidentiq.analysis.application.command;

import java.time.Instant;
import java.util.UUID;

public record ScheduleAutomaticInvestigationCommand(
        UUID kafkaEventId,
        UUID incidentId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String severity,
        String source,
        long incidentVersion,
        String correlationId,
        Instant occurredAt
) {
}
