package com.incidentiq.service.infrastructure.web.dto.request;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterServiceRequest(
        @NotBlank(message = "Service name is required")
        @Size(max = 150, message = "Service name must not exceed 150 characters")
        String name,

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @NotNull(message = "Environment is required")
        ServiceEnvironment environment,

        @Size(max = 150, message = "Technology stack must not exceed 150 characters")
        String technologyStack,

        @Size(max = 100, message = "Service version must not exceed 100 characters")
        String serviceVersion
) {
}
