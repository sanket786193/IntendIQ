package com.incidentiq.rag.domain.model;

import java.util.UUID;

public record ChunkMetadata(
        String documentTitle,
        DocumentType documentType,
        KnowledgeSourceType sourceType,
        DocumentCategory category,
        String sourceResourceId,
        UUID serviceId,
        String environment,
        VerificationStatus verificationStatus,
        String sectionHeading,
        Integer pageNumber,
        int revision
) {
}
