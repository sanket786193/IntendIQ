package com.incidentiq.messaging.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OutboxEvent(
        UUID id,
        String eventType,
        int schemaVersion,
        String aggregateType,
        UUID aggregateId,
        UUID projectId,
        UUID serviceId,
        String topic,
        String partitionKey,
        String payloadJson,
        OutboxStatus status,
        int attemptCount,
        Instant nextAttemptAt,
        String claimedBy,
        UUID claimToken,
        Instant claimedUntil,
        Instant createdAt,
        Instant publishedAt,
        String lastError,
        int replayCount,
        long version,
        long eventSequence
) {
    public OutboxEvent(
            UUID id,
            String eventType,
            int schemaVersion,
            String aggregateType,
            UUID aggregateId,
            UUID projectId,
            UUID serviceId,
            String topic,
            String partitionKey,
            String payloadJson,
            OutboxStatus status,
            int attemptCount,
            Instant nextAttemptAt,
            String claimedBy,
            UUID claimToken,
            Instant claimedUntil,
            Instant createdAt,
            Instant publishedAt,
            String lastError,
            int replayCount,
            long version
    ) {
        this(
                id, eventType, schemaVersion, aggregateType, aggregateId, projectId, serviceId,
                topic, partitionKey, payloadJson, status, attemptCount, nextAttemptAt,
                claimedBy, claimToken, claimedUntil, createdAt, publishedAt, lastError,
                replayCount, version, 0L
        );
    }

    public OutboxEvent {
        Objects.requireNonNull(id, "id must not be null");
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new IllegalArgumentException("aggregateType must not be blank");
        }
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic must not be blank");
        }
        if (partitionKey == null || partitionKey.isBlank()) {
            throw new IllegalArgumentException("partitionKey must not be blank");
        }
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new IllegalArgumentException("payloadJson must not be blank");
        }
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }
}
