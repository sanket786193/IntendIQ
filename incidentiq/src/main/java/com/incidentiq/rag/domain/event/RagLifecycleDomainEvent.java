package com.incidentiq.rag.domain.event;

import java.time.Instant;
import java.util.UUID;

public record RagLifecycleDomainEvent(
        String eventType,
        UUID documentId,
        UUID documentVersionId,
        UUID indexingJobId,
        UUID projectId,
        UUID serviceId,
        String environment,
        int revision,
        String documentType,
        String sourceType,
        int totalChunks,
        String embeddingModelKey,
        String failureCode,
        UUID actorId,
        String reason,
        long version,
        String correlationId,
        UUID causationId,
        Instant occurredAt
) {
}
