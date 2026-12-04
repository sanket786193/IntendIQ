package com.incidentiq.service.application.port.out;

public interface ServiceCredentialPolicyPort {

    int maxActivePerService();

    int defaultExpirationDays();

    int maxExpirationDays();
}
