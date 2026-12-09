package com.incidentiq.service.application.port.in;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only public cross-module facade exposed by {@code service} for downstream modules
 * ({@code ingestion}, {@code detection}, {@code incident}) to validate service-to-project ownership
 * and resolve service display names, environments, and lifecycle status.
 */
public interface ServiceDirectoryPort {

    boolean existsInProject(UUID projectId, UUID serviceId);

    Map<UUID, String> findServiceNamesByProjectId(UUID projectId, Collection<UUID> serviceIds);

    Optional<ServiceSummary> findServiceSummary(UUID projectId, UUID serviceId);

    Optional<ServiceMetadata> findServiceMetadata(UUID projectId, UUID serviceId);

    record ServiceSummary(
            UUID id,
            UUID projectId,
            String name,
            String environment,
            String status
    ) {
    }

    record ServiceMetadata(
            UUID id,
            UUID projectId,
            String name,
            String environment,
            String technologyStack,
            String serviceVersion,
            String status
    ) {
    }
}
