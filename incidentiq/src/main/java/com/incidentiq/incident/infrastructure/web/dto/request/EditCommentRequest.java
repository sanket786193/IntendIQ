package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EditCommentRequest(
        @NotBlank(message = "content is required") @Size(max = 5000) String content,
        Long expectedVersion
) {
}
