package com.incidentiq.messaging.domain.service;

import java.util.Objects;
import java.util.UUID;

/**
 * Produces deterministic partition keys ({@code projectId:serviceId}) so all events
 * from a single monitored service land on the same Kafka partition while distributing
 * distinct services across partitions.
 */
public final class PartitionKeyGenerator {

    private PartitionKeyGenerator() {
    }

    public static String forService(UUID projectId, UUID serviceId) {
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        return projectId + ":" + serviceId;
    }
}
