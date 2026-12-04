package com.incidentiq.service.application.result;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import java.util.UUID;

/**
 * Verified service context produced by {@code VerifyServiceCredentialUseCase} for future ingestion.
 */
public record VerifiedServiceCredential(
        UUID credentialId,
        UUID serviceId,
        UUID projectId,
        ServiceEnvironment environment
) {
}
