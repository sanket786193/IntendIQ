package com.incidentiq.service.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.support.PostCommitCacheInvalidation;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.service.application.command.RegisterServiceCommand;
import com.incidentiq.service.application.command.UpdateServiceCommand;
import com.incidentiq.service.application.port.in.ArchiveServiceUseCase;
import com.incidentiq.service.application.port.in.DisableServiceUseCase;
import com.incidentiq.service.application.port.in.EnableServiceUseCase;
import com.incidentiq.service.application.port.in.GetServiceUseCase;
import com.incidentiq.service.application.port.in.ListServicesUseCase;
import com.incidentiq.service.application.port.in.RegisterServiceUseCase;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import com.incidentiq.service.application.port.in.UpdateServiceUseCase;
import com.incidentiq.service.application.port.out.ServiceEventPublisherPort;
import com.incidentiq.service.application.port.out.ServiceRepositoryPort;
import com.incidentiq.service.application.query.ListServicesQuery;
import com.incidentiq.service.application.result.ServiceResult;
import com.incidentiq.service.domain.event.ServiceArchived;
import com.incidentiq.service.domain.event.ServiceDisabled;
import com.incidentiq.service.domain.event.ServiceEnabled;
import com.incidentiq.service.domain.event.ServiceRegistered;
import com.incidentiq.service.domain.event.ServiceUpdated;
import com.incidentiq.service.domain.exception.DuplicateServiceException;
import com.incidentiq.service.domain.exception.InvalidServiceInputException;
import com.incidentiq.service.domain.exception.ServiceNotFoundException;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceLifecycleService implements
        RegisterServiceUseCase,
        GetServiceUseCase,
        ListServicesUseCase,
        UpdateServiceUseCase,
        EnableServiceUseCase,
        DisableServiceUseCase,
        ArchiveServiceUseCase,
        ServiceDirectoryPort {

    private final ProjectAccessPort projectAccessPort;
    private final ServiceRepositoryPort serviceRepository;
    private final RecordResourceAuditUseCase auditUseCase;
    private final ServiceEventPublisherPort eventPublisher;
    private final Clock clock;
    private DistributedCachePort cachePort;

    public ServiceLifecycleService(
            ProjectAccessPort projectAccessPort,
            ServiceRepositoryPort serviceRepository,
            RecordResourceAuditUseCase auditUseCase,
            ServiceEventPublisherPort eventPublisher,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceRepository = serviceRepository;
        this.auditUseCase = auditUseCase;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setCachePort(DistributedCachePort cachePort) {
        this.cachePort = cachePort;
    }

    @Override
    @Transactional
    public ServiceResult register(RegisterServiceCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.REGISTER_SERVICE
        );
        ensureProjectActive(access);

        Instant now = Instant.now(clock);
        MonitoredService service = MonitoredService.register(
                command.projectId(),
                command.name(),
                command.description(),
                command.environment(),
                command.technologyStack(),
                command.serviceVersion(),
                command.actingUserId(),
                now
        );

        if (serviceRepository.existsByProjectAndSlugAndEnvironment(
                command.projectId(), service.getSlug(), service.getEnvironment())) {
            throw new DuplicateServiceException(
                    "Service '" + service.getSlug() + "' already exists in environment " + service.getEnvironment()
            );
        }

        MonitoredService saved = serviceRepository.saveNew(service);

        auditUseCase.record(
                command.actingUserId(),
                command.projectId(),
                saved.getId().value(),
                ResourceAuditAction.SERVICE_REGISTERED,
                "SERVICE",
                saved.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("name", saved.getName(), "slug", saved.getSlug(), "environment", saved.getEnvironment().name())
        );

        eventPublisher.publish(new ServiceRegistered(
                UUID.randomUUID(), command.projectId(), saved.getId().value(),
                saved.getSlug(), saved.getEnvironment(), command.actingUserId(), now
        ));

        return ServiceResult.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceResult getService(UUID projectId, UUID serviceId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_SERVICES);
        if (cachePort != null) {
            return cachePort.getOrLoad(
                    CacheKeyBuilder.serviceMetadata(projectId, serviceId),
                    Duration.ofMinutes(10),
                    ServiceResult.class,
                    () -> {
                        MonitoredService service = serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
                                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));
                        return ServiceResult.from(service);
                    });
        }
        MonitoredService service = serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));
        return ServiceResult.from(service);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ServiceResult> listServices(ListServicesQuery query) {
        projectAccessPort.requireAccess(query.projectId(), query.actingUserId(), ProjectPermission.VIEW_SERVICES);
        PagedResponse<MonitoredService> page = serviceRepository.findByProject(query);
        return new PagedResponse<>(
                page.content().stream().map(ServiceResult::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages(),
                page.first(),
                page.last()
        );
    }

    @Override
    @Transactional
    public ServiceResult update(UpdateServiceCommand command) {
        if (command.name() == null && command.description() == null
                && command.technologyStack() == null && command.serviceVersion() == null) {
            throw new InvalidServiceInputException("At least one updatable service field must be provided");
        }

        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.UPDATE_SERVICE
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(command.serviceId()), command.projectId())
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        Instant now = Instant.now(clock);
        service.updateConfiguration(
                command.name(), command.description(), command.technologyStack(), command.serviceVersion(), now
        );
        MonitoredService updated = serviceRepository.update(service);

        auditUseCase.record(
                command.actingUserId(),
                command.projectId(),
                updated.getId().value(),
                ResourceAuditAction.SERVICE_UPDATED,
                "SERVICE",
                updated.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("name", updated.getName())
        );

        eventPublisher.publish(new ServiceUpdated(
                UUID.randomUUID(), command.projectId(), updated.getId().value(), command.actingUserId(), now
        ));
        PostCommitCacheInvalidation.evictKeyAfterCommit(
                cachePort, CacheKeyBuilder.serviceMetadata(command.projectId(), updated.getId().value()));

        return ServiceResult.from(updated);
    }

    @Override
    @Transactional
    public ServiceResult disable(UUID projectId, UUID serviceId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.UPDATE_SERVICE
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(serviceId), projectId)
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        Instant now = Instant.now(clock);
        service.disable(now);
        MonitoredService updated = serviceRepository.update(service);

        auditUseCase.record(
                actingUserId, projectId, updated.getId().value(),
                ResourceAuditAction.SERVICE_DISABLED, "SERVICE", updated.getId().value(),
                AuditOutcome.SUCCESS, Map.of("status", updated.getStatus().name())
        );
        eventPublisher.publish(new ServiceDisabled(
                UUID.randomUUID(), projectId, updated.getId().value(), actingUserId, now
        ));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, projectId);

        return ServiceResult.from(updated);
    }

    @Override
    @Transactional
    public ServiceResult enable(UUID projectId, UUID serviceId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.UPDATE_SERVICE
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(serviceId), projectId)
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        Instant now = Instant.now(clock);
        service.enable(now);
        MonitoredService updated = serviceRepository.update(service);

        auditUseCase.record(
                actingUserId, projectId, updated.getId().value(),
                ResourceAuditAction.SERVICE_ENABLED, "SERVICE", updated.getId().value(),
                AuditOutcome.SUCCESS, Map.of("status", updated.getStatus().name())
        );
        eventPublisher.publish(new ServiceEnabled(
                UUID.randomUUID(), projectId, updated.getId().value(), actingUserId, now
        ));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, projectId);

        return ServiceResult.from(updated);
    }

    @Override
    @Transactional
    public ServiceResult archive(UUID projectId, UUID serviceId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.ARCHIVE_SERVICE
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(serviceId), projectId)
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        Instant now = Instant.now(clock);
        service.archive(now);
        MonitoredService updated = serviceRepository.update(service);

        auditUseCase.record(
                actingUserId, projectId, updated.getId().value(),
                ResourceAuditAction.SERVICE_ARCHIVED, "SERVICE", updated.getId().value(),
                AuditOutcome.SUCCESS, Map.of("status", updated.getStatus().name())
        );
        eventPublisher.publish(new ServiceArchived(
                UUID.randomUUID(), projectId, updated.getId().value(), actingUserId, now
        ));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, projectId);

        return ServiceResult.from(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsInProject(UUID projectId, UUID serviceId) {
        return serviceRepository.existsByIdAndProjectId(serviceId, projectId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findServiceNamesByProjectId(UUID projectId, Collection<UUID> serviceIds) {
        return serviceRepository.findNamesByProjectIdAndIdIn(projectId, serviceIds);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<ServiceSummary> findServiceSummary(UUID projectId, UUID serviceId) {
        if (projectId == null || serviceId == null) {
            return java.util.Optional.empty();
        }
        return serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
                .map(s -> new ServiceSummary(
                        s.getId().value(),
                        s.getProjectId(),
                        s.getName(),
                        s.getEnvironment().name(),
                        s.getStatus().name()
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<ServiceMetadata> findServiceMetadata(UUID projectId, UUID serviceId) {
        if (projectId == null || serviceId == null) {
            return java.util.Optional.empty();
        }
        return serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
                .map(s -> new ServiceMetadata(
                        s.getId().value(),
                        s.getProjectId(),
                        s.getName(),
                        s.getEnvironment().name(),
                        s.getTechnologyStack(),
                        s.getServiceVersion(),
                        s.getStatus().name()
                ));
    }

    private void ensureProjectActive(ProjectAccessContext access) {
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow service modifications");
        }
    }
}
