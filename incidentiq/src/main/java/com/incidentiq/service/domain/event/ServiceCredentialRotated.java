package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceCredentialRotated(
        UUID eventId, UUID projectId, UUID serviceId, UUID oldCredentialId, UUID newCredentialId, UUID rotatedBy, Instant occurredAt
) {
}
