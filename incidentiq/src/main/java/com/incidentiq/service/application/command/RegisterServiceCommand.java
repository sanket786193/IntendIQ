package com.incidentiq.service.application.command;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import java.util.UUID;

public record RegisterServiceCommand(
        UUID projectId,
        UUID actingUserId,
        String name,
        String description,
        ServiceEnvironment environment,
        String technologyStack,
        String serviceVersion
) {
}
