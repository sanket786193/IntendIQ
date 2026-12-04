package com.incidentiq.service.application.port.out;

import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceCredentialRepositoryPort {

    ServiceCredential saveNew(ServiceCredential credential);

    ServiceCredential update(ServiceCredential credential);

    long countByServiceIdAndStatus(ServiceId serviceId, CredentialStatus status);

    List<ServiceCredential> findAllByServiceId(ServiceId serviceId);

    Optional<ServiceCredential> findByIdAndServiceIdForUpdate(UUID credentialId, ServiceId serviceId);

    Optional<ServiceCredential> findByKeyIdentifier(String keyIdentifier);

    void touchLastUsedIfOlderThan(UUID credentialId, Instant now, Instant threshold);
}
