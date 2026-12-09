package com.incidentiq.rag.infrastructure.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

public record SearchKnowledgeRequest(
        @NotBlank(message = "query is required") @Size(max = 1000) String query,
        String strategy,
        UUID serviceId,
        @Size(max = 30) String environment,
        Set<String> documentTypes,
        @Min(1) @Max(20) Integer topK
) {
}
