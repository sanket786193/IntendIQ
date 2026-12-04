package com.incidentiq.ingestion.application.port.out;

import java.util.UUID;

/**
 * Outbound rate-limiting port for ingestion endpoints.
 * Charged by both request count and event count per serviceId (not per credentialId)
 * so creating multiple credentials cannot bypass service quotas.
 */
public interface IngestionRateLimiterPort {

    void acquireAndCheckServiceQuota(UUID serviceId, int eventCount);

    void releaseConcurrencySlot();
}
