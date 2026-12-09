package com.incidentiq.rag.application.command;

import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.DocumentType;
import java.util.UUID;

public record UploadKnowledgeDocumentCommand(
        UUID projectId,
        UUID actingUserId,
        UUID serviceId,
        String environment,
        String title,
        String description,
        DocumentType documentType,
        DocumentCategory category,
        String filename,
        String declaredContentType,
        byte[] contentBytes
) {
}
