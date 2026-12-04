package com.incidentiq.service.application.command;

import java.util.UUID;

public record GenerateServiceCredentialCommand(
        UUID projectId,
        UUID serviceId,
        UUID actingUserId,
        String name,
        Integer expiresInDays
) {
}
