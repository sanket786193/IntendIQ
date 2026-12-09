package com.incidentiq.incident.application.command;

import java.util.UUID;

public record UpdateIncidentDetailsCommand(
        UUID projectId,
        UUID incidentId,
        UUID actingUserId,
        String title,
        String description,
        String investigationSummary,
        String suspectedCause,
        Long expectedVersion
) {
}
