package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectOwnershipTransferred(
        UUID eventId, UUID projectId, UUID previousOwnerId, UUID newOwnerId, Instant occurredAt
) {
}
