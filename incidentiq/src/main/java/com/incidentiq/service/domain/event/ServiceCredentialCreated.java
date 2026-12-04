package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceCredentialCreated(
        UUID eventId, UUID projectId, UUID serviceId, UUID credentialId, String displayPrefix, UUID createdBy, Instant occurredAt
) {
}
