package com.incidentiq.service.application.result;

import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceStatus;
import java.time.Instant;
import java.util.UUID;

public record ServiceResult(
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
    public static ServiceResult from(MonitoredService service) {
        return new ServiceResult(
                service.getId().value(),
                service.getProjectId(),
                service.getName(),
                service.getSlug(),
                service.getDescription(),
                service.getEnvironment(),
                service.getTechnologyStack(),
                service.getServiceVersion(),
                service.getStatus(),
                service.getCreatedAt(),
                service.getUpdatedAt(),
                service.getArchivedAt()
        );
    }
}
