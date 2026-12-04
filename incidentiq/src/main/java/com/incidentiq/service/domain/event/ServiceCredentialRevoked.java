package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceCredentialRevoked(
        UUID eventId, UUID projectId, UUID serviceId, UUID credentialId, UUID revokedBy, Instant occurredAt
) {
}
