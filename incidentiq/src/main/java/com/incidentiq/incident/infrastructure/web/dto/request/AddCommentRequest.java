package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddCommentRequest(
        String commentType,
        @NotBlank(message = "content is required") @Size(max = 5000) String content
) {
}
