package com.incidentiq.rag.application.command;

import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.VerificationStatus;
import java.util.UUID;

public record UpdateKnowledgeDocumentCommand(
        UUID projectId,
        UUID documentId,
        UUID actingUserId,
        UUID serviceId,
        String environment,
        String title,
        String description,
        DocumentCategory category,
        String content,
        VerificationStatus verificationStatus,
        Long expectedVersion
) {
}
