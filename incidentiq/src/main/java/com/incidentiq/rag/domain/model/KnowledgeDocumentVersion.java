package com.incidentiq.rag.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record KnowledgeDocumentVersion(
        UUID id,
        UUID projectId,
        UUID documentId,
        int revision,
        String contentChecksum,
        String rawFormat,
        String sanitizedContent,
        Map<String, Object> sourceMetadata,
        String embeddingModelKey,
        int embeddingDimension,
        String preprocessingVersion,
        DocumentVersionStatus status,
        Instant createdAt,
        Instant indexedAt
) {
}
