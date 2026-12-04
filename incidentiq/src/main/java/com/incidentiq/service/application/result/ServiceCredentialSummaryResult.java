package com.incidentiq.service.application.result;

import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.domain.model.ServiceCredential;
import java.time.Instant;
import java.util.UUID;

/**
 * Masked credential summary returned on listing (never contains raw secrets or hashes).
 */
public record ServiceCredentialSummaryResult(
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
    public static ServiceCredentialSummaryResult from(ServiceCredential credential) {
        return new ServiceCredentialSummaryResult(
                credential.getId(),
                credential.getServiceId().value(),
                credential.getName(),
                credential.getDisplayPrefix(),
                credential.getStatus(),
                credential.getCreatedAt(),
                credential.getExpiresAt(),
                credential.getRevokedAt(),
                credential.getLastUsedAt()
        );
    }
}
