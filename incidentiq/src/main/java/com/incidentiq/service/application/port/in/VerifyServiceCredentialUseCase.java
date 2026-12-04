package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.result.VerifiedServiceCredential;

/**
 * Reusable credential verification contract prepared for Phase 04 Log Ingestion.
 */
public interface VerifyServiceCredentialUseCase {

    VerifiedServiceCredential verify(String rawApiKey);
}
