package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.domain.model.KnowledgeDocument;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeDocumentResponse(
        UUID id,
        UUID projectId,
        UUID serviceId,
        String environment,
        String title,
        String description,
        String documentType,
        String sourceType,
        String category,
        String sourceResourceId,
        String sourceFilename,
        UUID activeVersionId,
        String status,
        String verificationStatus,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt,
        Instant lastIndexedAt,
        long version
) {
    public static KnowledgeDocumentResponse from(KnowledgeDocument d) {
        return new KnowledgeDocumentResponse(
                d.getId(),
                d.getProjectId(),
                d.getServiceId(),
                d.getEnvironment(),
                d.getTitle(),
                d.getDescription(),
                d.getDocumentType().name(),
                d.getSourceType().name(),
                d.getCategory().name(),
                d.getSourceResourceId(),
                d.getSourceFilename(),
                d.getActiveVersionId(),
                d.getStatus().name(),
                d.getVerificationStatus().name(),
                d.getCreatedBy(),
                d.getCreatedAt(),
                d.getUpdatedAt(),
                d.getLastIndexedAt(),
                d.getVersion()
        );
    }
}
