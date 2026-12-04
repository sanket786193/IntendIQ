package com.incidentiq.service.infrastructure.web.dto.response;

import com.incidentiq.service.application.result.ServiceResult;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceStatus;
import java.time.Instant;
import java.util.UUID;

public record ServiceResponse(
        UUID id,
        UUID projectId,
        String name,
        String slug,
        String description,
        ServiceEnvironment environment,
        String technologyStack,
        String serviceVersion,
        ServiceStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
    public static ServiceResponse from(ServiceResult result) {
        return new ServiceResponse(
                result.id(),
                result.projectId(),
                result.name(),
                result.slug(),
                result.description(),
                result.environment(),
                result.technologyStack(),
                result.serviceVersion(),
                result.status(),
                result.createdAt(),
                result.updatedAt(),
                result.archivedAt()
        );
    }
}
