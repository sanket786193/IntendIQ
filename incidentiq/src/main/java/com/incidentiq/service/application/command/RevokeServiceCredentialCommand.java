package com.incidentiq.service.application.command;

import java.util.UUID;

public record RevokeServiceCredentialCommand(
        UUID projectId,
        UUID serviceId,
        UUID credentialId,
        UUID actingUserId
) {
}
