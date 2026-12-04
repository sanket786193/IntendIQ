package com.incidentiq.service.application.result;

import com.incidentiq.service.domain.model.CredentialStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Returned ONCE at credential creation or rotation. Never persisted or logged.
 */
public record GeneratedServiceCredentialResult(
        UUID credentialId,
        UUID serviceId,
        String name,
        String apiKey,
        String maskedKey,
        CredentialStatus status,
        Instant expiresAt,
        Instant createdAt
) {
    @Override
    public String toString() {
        return "GeneratedServiceCredentialResult{credentialId=" + credentialId + ", maskedKey='" + maskedKey + "'}";
    }
}
