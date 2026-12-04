package com.incidentiq.service.infrastructure.web.dto.response;

import com.incidentiq.service.application.result.ServiceCredentialSummaryResult;
import com.incidentiq.service.domain.model.CredentialStatus;
import java.time.Instant;
import java.util.UUID;

public record ServiceCredentialSummaryResponse(
        UUID credentialId,
        UUID serviceId,
        String name,
        String maskedKey,
        CredentialStatus status,
        Instant createdAt,
        Instant expiresAt,
        Instant revokedAt,
        Instant lastUsedAt
) {
    public static ServiceCredentialSummaryResponse from(ServiceCredentialSummaryResult result) {
        return new ServiceCredentialSummaryResponse(
                result.credentialId(),
                result.serviceId(),
                result.name(),
                result.maskedKey(),
                result.status(),
                result.createdAt(),
                result.expiresAt(),
                result.revokedAt(),
                result.lastUsedAt()
        );
    }
}
