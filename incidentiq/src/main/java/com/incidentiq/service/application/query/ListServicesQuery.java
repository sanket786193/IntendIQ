package com.incidentiq.service.application.query;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceStatus;
import java.util.UUID;

public record ListServicesQuery(
        UUID projectId,
        UUID actingUserId,
        ServiceEnvironment environment,
        ServiceStatus status,
        String search,
        int page,
        int size,
        String sortBy,
        String sortDirection
) {
}
