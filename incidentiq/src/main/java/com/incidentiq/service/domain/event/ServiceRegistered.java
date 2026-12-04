package com.incidentiq.service.domain.event;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import java.time.Instant;
import java.util.UUID;

public record ServiceRegistered(
        UUID eventId, UUID projectId, UUID serviceId, String slug, ServiceEnvironment environment, UUID createdBy, Instant occurredAt
) {
}
