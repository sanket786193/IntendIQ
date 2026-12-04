package com.incidentiq.service.application.port.in;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only public cross-module facade exposed by {@code service} for {@code ingestion}
 * to validate service-to-project ownership and resolve service display names.
 */
public interface ServiceDirectoryPort {

    boolean existsInProject(UUID projectId, UUID serviceId);

    Map<UUID, String> findServiceNamesByProjectId(UUID projectId, Collection<UUID> serviceIds);
}
