package com.incidentiq.service.application.command;

import java.util.UUID;

public record UpdateServiceCommand(
        UUID projectId,
        UUID serviceId,
        UUID actingUserId,
        String name,
        String description,
        String technologyStack,
        String serviceVersion
) {
}
