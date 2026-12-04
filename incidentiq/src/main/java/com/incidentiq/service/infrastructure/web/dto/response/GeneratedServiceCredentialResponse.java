package com.incidentiq.service.infrastructure.web.dto.response;

import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;
import com.incidentiq.service.domain.model.CredentialStatus;
import java.time.Instant;
import java.util.UUID;

public record GeneratedServiceCredentialResponse(
        UUID credentialId,
        UUID serviceId,
        String name,
        String apiKey,
        String maskedKey,
        CredentialStatus status,
        Instant expiresAt,
        Instant createdAt
) {
    public static GeneratedServiceCredentialResponse from(GeneratedServiceCredentialResult result) {
        return new GeneratedServiceCredentialResponse(
                result.credentialId(),
                result.serviceId(),
                result.name(),
                result.apiKey(),
                result.maskedKey(),
                result.status(),
                result.expiresAt(),
                result.createdAt()
        );
    }

    @Override
    public String toString() {
        return "GeneratedServiceCredentialResponse{credentialId=" + credentialId + ", maskedKey='" + maskedKey + "'}";
    }
}
