package com.incidentiq.service.application.command;

import java.util.UUID;

public record RotateServiceCredentialCommand(
        UUID projectId,
        UUID serviceId,
        UUID credentialId,
        UUID actingUserId,
        Integer expiresInDays
) {
}
