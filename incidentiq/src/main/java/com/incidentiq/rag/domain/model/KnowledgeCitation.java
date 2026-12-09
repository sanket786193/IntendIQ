package com.incidentiq.rag.domain.model;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeCitation(
        String citationIdentifier,
        UUID documentId,
        int revision,
        UUID chunkId,
        DocumentType documentType,
        String sourceTitle,
        String sourceResourceId,
        VerificationStatus verificationStatus,
        String sectionOrPage,
        String sanitizedExcerpt,
        double score,
        Instant retrievedAt
) {
}
