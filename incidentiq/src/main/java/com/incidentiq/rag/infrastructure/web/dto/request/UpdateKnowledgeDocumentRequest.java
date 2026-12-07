package com.incidentiq.rag.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateKnowledgeDocumentRequest(
        UUID serviceId,
        @Size(max = 30) String environment,
        @Size(max = 255) String title,
        @Size(max = 2000) String description,
        @Size(max = 50) String category,
        @Size(max = 1_000_000) String content,
        @Size(max = 30) String verificationStatus,
        Long expectedVersion
) {
}
