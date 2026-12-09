package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record KnowledgeDocumentVersionResponse(
        UUID id,
        UUID documentId,
        int revision,
        String contentChecksum,
        String rawFormat,
        Map<String, Object> sourceMetadata,
        String embeddingModelKey,
        int embeddingDimension,
        String preprocessingVersion,
        String status,
        Instant createdAt,
        Instant indexedAt
) {
    public static KnowledgeDocumentVersionResponse from(KnowledgeDocumentVersion v) {
        return new KnowledgeDocumentVersionResponse(
                v.id(), v.documentId(), v.revision(), v.contentChecksum(), v.rawFormat(),
                v.sourceMetadata(), v.embeddingModelKey(), v.embeddingDimension(),
                v.preprocessingVersion(), v.status().name(), v.createdAt(), v.indexedAt()
        );
    }
}
