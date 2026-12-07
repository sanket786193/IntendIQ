package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.domain.model.ChunkMetadata;
import com.incidentiq.rag.domain.model.DocumentChunk;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeChunkResponse(
        UUID id,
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
    public static KnowledgeChunkResponse from(DocumentChunk c) {
        return new KnowledgeChunkResponse(
                c.id(), c.documentId(), c.documentVersionId(), c.chunkIndex(),
                c.sectionHeading(), c.pageNumber(), c.content(), c.contentChecksum(),
                c.metadata(), c.tokenCount(), c.createdAt()
        );
    }
}
