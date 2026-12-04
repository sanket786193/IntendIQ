package com.incidentiq.service.infrastructure.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RotateServiceCredentialRequest(
        @Min(value = 1, message = "expiresInDays must be at least 1")
        @Max(value = 365, message = "expiresInDays must not exceed 365")
        Integer expiresInDays
) {
}
