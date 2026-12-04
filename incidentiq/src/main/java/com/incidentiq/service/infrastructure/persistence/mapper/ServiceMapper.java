package com.incidentiq.service.infrastructure.persistence.mapper;

import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceId;
import com.incidentiq.service.infrastructure.persistence.entity.MonitoredServiceEntity;
import com.incidentiq.service.infrastructure.persistence.entity.ServiceCredentialEntity;
import org.springframework.stereotype.Component;

@Component
public class ServiceMapper {

    public MonitoredService toDomain(MonitoredServiceEntity entity) {
        return MonitoredService.reconstitute(
                ServiceId.of(entity.getId()),
                entity.getProjectId(),
                entity.getName(),
                entity.getSlug(),
                entity.getDescription(),
                entity.getEnvironment(),
                entity.getTechnologyStack(),
                entity.getServiceVersion(),
                entity.getStatus(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getArchivedAt(),
                entity.getVersion()
        );
    }

    public MonitoredServiceEntity toNewEntity(MonitoredService service) {
        return new MonitoredServiceEntity(
                service.getId().value(),
                service.getProjectId(),
                service.getName(),
                service.getSlug(),
                service.getDescription(),
                service.getEnvironment(),
                service.getTechnologyStack(),
                service.getServiceVersion(),
                service.getStatus(),
                service.getCreatedBy(),
                service.getCreatedAt(),
                service.getUpdatedAt(),
                service.getArchivedAt()
        );
    }

    public ServiceCredential toDomain(ServiceCredentialEntity entity) {
        return ServiceCredential.reconstitute(
                entity.getId(),
                ServiceId.of(entity.getServiceId()),
                entity.getKeyIdentifier(),
                entity.getSecretHash(),
                entity.getDisplayPrefix(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getRevokedAt(),
                entity.getLastUsedAt(),
                entity.getRotatedFromId()
        );
    }

    public ServiceCredentialEntity toNewEntity(ServiceCredential credential) {
        return new ServiceCredentialEntity(
                credential.getId(),
                credential.getServiceId().value(),
                credential.getKeyIdentifier(),
                credential.getSecretHash(),
                credential.getDisplayPrefix(),
                credential.getName(),
                credential.getStatus(),
                credential.getCreatedBy(),
                credential.getCreatedAt(),
                credential.getExpiresAt(),
                credential.getRevokedAt(),
                credential.getLastUsedAt(),
                credential.getRotatedFromId()
        );
    }
}
