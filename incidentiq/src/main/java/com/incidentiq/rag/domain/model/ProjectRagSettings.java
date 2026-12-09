package com.incidentiq.rag.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ProjectRagSettings(
        UUID projectId,
        boolean ragEnabled,
        boolean autoIndexIncidents,
        RetrievalStrategy defaultStrategy,
        int topK,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
}
