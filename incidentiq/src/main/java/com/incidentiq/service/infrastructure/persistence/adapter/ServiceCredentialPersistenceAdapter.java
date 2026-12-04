package com.incidentiq.service.infrastructure.persistence.adapter;

import com.incidentiq.service.application.port.out.ServiceCredentialRepositoryPort;
import com.incidentiq.service.domain.exception.CredentialNotFoundException;
import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceId;
import com.incidentiq.service.infrastructure.persistence.entity.ServiceCredentialEntity;
import com.incidentiq.service.infrastructure.persistence.mapper.ServiceMapper;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ServiceCredentialPersistenceAdapter implements ServiceCredentialRepositoryPort {

    private final SpringDataServiceCredentialRepository repository;
    private final ServiceMapper mapper;
    private final EntityManager entityManager;

    public ServiceCredentialPersistenceAdapter(
            SpringDataServiceCredentialRepository repository,
            ServiceMapper mapper,
            EntityManager entityManager
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    public ServiceCredential saveNew(ServiceCredential credential) {
        ServiceCredentialEntity entity = mapper.toNewEntity(credential);
        entityManager.persist(entity);
        entityManager.flush();
        return mapper.toDomain(entity);
    }

    @Override
    public ServiceCredential update(ServiceCredential credential) {
        ServiceCredentialEntity entity = repository.findById(credential.getId())
                .orElseThrow(() -> new CredentialNotFoundException("Service credential not found"));
        entity.setStatus(credential.getStatus());
        entity.setRevokedAt(credential.getRevokedAt());
        entity.setLastUsedAt(credential.getLastUsedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public long countByServiceIdAndStatus(ServiceId serviceId, CredentialStatus status) {
        return repository.countByServiceIdAndStatus(serviceId.value(), status);
    }

    @Override
    public List<ServiceCredential> findAllByServiceId(ServiceId serviceId) {
        return repository.findByServiceIdOrderByCreatedAtDesc(serviceId.value())
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public Optional<ServiceCredential> findByIdAndServiceIdForUpdate(UUID credentialId, ServiceId serviceId) {
        return repository.findByIdAndServiceIdForUpdate(credentialId, serviceId.value())
                .map(mapper::toDomain);
    }

    @Override
    public Optional<ServiceCredential> findByKeyIdentifier(String keyIdentifier) {
        return repository.findByKeyIdentifier(keyIdentifier).map(mapper::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void touchLastUsedIfOlderThan(UUID credentialId, Instant now, Instant threshold) {
        repository.touchLastUsedIfOlderThan(credentialId, now, threshold);
    }
}
