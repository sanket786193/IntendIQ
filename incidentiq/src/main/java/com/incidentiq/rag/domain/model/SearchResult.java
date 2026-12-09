package com.incidentiq.rag.domain.model;

import java.util.UUID;

public record SearchResult(
        UUID chunkId,
        UUID documentId,
        UUID documentVersionId,
        int revision,
        String title,
        DocumentType documentType,
        KnowledgeSourceType sourceType,
        String sourceResourceId,
        UUID serviceId,
        String environment,
        VerificationStatus verificationStatus,
        String sectionHeading,
        Integer pageNumber,
        String content,
        int tokenCount,
        int rank,
        double score,
        String matchSource
) {
}
