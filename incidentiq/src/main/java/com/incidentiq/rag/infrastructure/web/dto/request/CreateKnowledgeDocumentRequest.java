package com.incidentiq.rag.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateKnowledgeDocumentRequest(
        UUID serviceId,
        @Size(max = 30) String environment,
        @NotBlank(message = "title is required") @Size(max = 255) String title,
        @Size(max = 2000) String description,
        @NotBlank(message = "documentType is required") String documentType,
        @Size(max = 50) String category,
        @NotBlank(message = "content is required") @Size(max = 1_000_000) String content
) {
}
