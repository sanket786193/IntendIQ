package com.incidentiq.security.principal;

import java.util.UUID;

/**
 * Authenticated machine principal representing a verified monitored service
 * for log ingestion endpoints. Strictly separate from human JWT principals.
 */
public record ServicePrincipal(
        UUID serviceId,
        UUID projectId,
        String environment,
        UUID credentialId
) {
    @Override
    public String toString() {
        return "ServicePrincipal{serviceId=" + serviceId + ", projectId=" + projectId
                + ", environment='" + environment + "'}";
    }
}
