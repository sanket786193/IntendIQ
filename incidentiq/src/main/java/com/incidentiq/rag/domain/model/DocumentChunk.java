package com.incidentiq.rag.domain.model;

import java.time.Instant;
import java.util.UUID;

public record DocumentChunk(
        UUID id,
        UUID projectId,
        UUID documentId,
        UUID documentVersionId,
        int chunkIndex,
        String sectionHeading,
        Integer pageNumber,
        String content,
        String contentChecksum,
        ChunkMetadata metadata,
        int tokenCount,
        Instant createdAt
) {
}
