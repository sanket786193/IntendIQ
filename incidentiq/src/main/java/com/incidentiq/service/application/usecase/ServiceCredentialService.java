package com.incidentiq.service.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.service.application.command.GenerateServiceCredentialCommand;
import com.incidentiq.service.application.command.RevokeServiceCredentialCommand;
import com.incidentiq.service.application.command.RotateServiceCredentialCommand;
import com.incidentiq.service.application.port.in.GenerateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.ListServiceCredentialsUseCase;
import com.incidentiq.service.application.port.in.RevokeServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.RotateServiceCredentialUseCase;
import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort;
import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort.GeneratedKeyMaterial;
import com.incidentiq.service.application.port.out.ServiceCredentialPolicyPort;
import com.incidentiq.service.application.port.out.ServiceCredentialRepositoryPort;
import com.incidentiq.service.application.port.out.ServiceEventPublisherPort;
import com.incidentiq.service.application.port.out.ServiceRepositoryPort;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;
import com.incidentiq.service.application.result.ServiceCredentialSummaryResult;
import com.incidentiq.service.domain.event.ServiceCredentialCreated;
import com.incidentiq.service.domain.event.ServiceCredentialRevoked;
import com.incidentiq.service.domain.event.ServiceCredentialRotated;
import com.incidentiq.service.domain.exception.CredentialAlreadyRevokedException;
import com.incidentiq.service.domain.exception.CredentialLimitExceededException;
import com.incidentiq.service.domain.exception.CredentialNotFoundException;
import com.incidentiq.service.domain.exception.InvalidServiceInputException;
import com.incidentiq.service.domain.exception.ServiceNotFoundException;
import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceId;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages service ingestion credentials with single-display plaintext secrets,
 * configurable active limits, pessimistic-locked atomic rotation, and idempotent revocation.
 */
@Service
public class ServiceCredentialService implements
        GenerateServiceCredentialUseCase,
        ListServiceCredentialsUseCase,
        RotateServiceCredentialUseCase,
        RevokeServiceCredentialUseCase {

    private final ProjectAccessPort projectAccessPort;
    private final ServiceRepositoryPort serviceRepository;
    private final ServiceCredentialRepositoryPort credentialRepository;
    private final ServiceCredentialCryptoPort cryptoPort;
    private final ServiceCredentialPolicyPort policyPort;
    private final RecordResourceAuditUseCase auditUseCase;
    private final ServiceEventPublisherPort eventPublisher;
    private final Clock clock;

    public ServiceCredentialService(
            ProjectAccessPort projectAccessPort,
            ServiceRepositoryPort serviceRepository,
            ServiceCredentialRepositoryPort credentialRepository,
            ServiceCredentialCryptoPort cryptoPort,
            ServiceCredentialPolicyPort policyPort,
            RecordResourceAuditUseCase auditUseCase,
            ServiceEventPublisherPort eventPublisher,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceRepository = serviceRepository;
        this.credentialRepository = credentialRepository;
        this.cryptoPort = cryptoPort;
        this.policyPort = policyPort;
        this.auditUseCase = auditUseCase;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public GeneratedServiceCredentialResult generate(GenerateServiceCredentialCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_CREDENTIALS
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(command.serviceId()), command.projectId())
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));
        service.ensureActive();

        long activeCount = credentialRepository.countByServiceIdAndStatus(service.getId(), CredentialStatus.ACTIVE);
        if (activeCount >= policyPort.maxActivePerService()) {
            throw new CredentialLimitExceededException(
                    "Maximum active credential limit (" + policyPort.maxActivePerService() + ") reached for service"
            );
        }

        Instant now = Instant.now(clock);
        Instant expiresAt = computeExpiration(command.expiresInDays(), now);
        GeneratedKeyMaterial material = cryptoPort.generate(service.getEnvironment());

        ServiceCredential credential = ServiceCredential.issueNew(
                service.getId(),
                material.keyIdentifier(),
                material.secretHash(),
                material.displayPrefix(),
                command.name(),
                command.actingUserId(),
                now,
                expiresAt,
                null
        );
        ServiceCredential saved = credentialRepository.saveNew(credential);

        auditUseCase.record(
                command.actingUserId(),
                command.projectId(),
                service.getId().value(),
                ResourceAuditAction.SERVICE_CREDENTIAL_CREATED,
                "SERVICE_CREDENTIAL",
                saved.getId(),
                AuditOutcome.SUCCESS,
                Map.of("displayPrefix", saved.getDisplayPrefix())
        );

        eventPublisher.publish(new ServiceCredentialCreated(
                UUID.randomUUID(), command.projectId(), service.getId().value(),
                saved.getId(), saved.getDisplayPrefix(), command.actingUserId(), now
        ));

        return new GeneratedServiceCredentialResult(
                saved.getId(),
                service.getId().value(),
                saved.getName(),
                material.fullApiKey(),
                saved.getDisplayPrefix(),
                saved.getStatus(),
                saved.getExpiresAt(),
                saved.getCreatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceCredentialSummaryResult> listCredentials(UUID projectId, UUID serviceId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_SERVICES);
        MonitoredService service = serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        return credentialRepository.findAllByServiceId(service.getId())
                .stream()
                .map(ServiceCredentialSummaryResult::from)
                .toList();
    }

    @Override
    @Transactional
    public GeneratedServiceCredentialResult rotate(RotateServiceCredentialCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_CREDENTIALS
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
                        ServiceId.of(command.serviceId()), command.projectId())
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));
        service.ensureActive();

        // Pessimistic row lock ensures concurrent rotation requests cannot produce two active successors.
        ServiceCredential oldCredential = credentialRepository
                .findByIdAndServiceIdForUpdate(command.credentialId(), service.getId())
                .orElseThrow(() -> new CredentialNotFoundException("Service credential not found"));

        if (oldCredential.isRevoked()) {
            throw new CredentialAlreadyRevokedException("Revoked credentials cannot be rotated");
        }

        Instant now = Instant.now(clock);
        oldCredential.revoke(now);
        credentialRepository.update(oldCredential);

        Instant expiresAt = computeExpiration(command.expiresInDays(), now);
        GeneratedKeyMaterial material = cryptoPort.generate(service.getEnvironment());
        ServiceCredential replacement = ServiceCredential.issueNew(
                service.getId(),
                material.keyIdentifier(),
                material.secretHash(),
                material.displayPrefix(),
                oldCredential.getName(),
                command.actingUserId(),
                now,
                expiresAt,
                oldCredential.getId()
        );
        ServiceCredential savedReplacement = credentialRepository.saveNew(replacement);

        auditUseCase.record(
                command.actingUserId(),
                command.projectId(),
                service.getId().value(),
                ResourceAuditAction.SERVICE_CREDENTIAL_ROTATED,
                "SERVICE_CREDENTIAL",
                savedReplacement.getId(),
                AuditOutcome.SUCCESS,
                Map.of(
                        "oldCredentialId", oldCredential.getId().toString(),
                        "newDisplayPrefix", savedReplacement.getDisplayPrefix()
                )
        );

        eventPublisher.publish(new ServiceCredentialRotated(
                UUID.randomUUID(), command.projectId(), service.getId().value(),
                oldCredential.getId(), savedReplacement.getId(), command.actingUserId(), now
        ));

        return new GeneratedServiceCredentialResult(
                savedReplacement.getId(),
                service.getId().value(),
                savedReplacement.getName(),
                material.fullApiKey(),
                savedReplacement.getDisplayPrefix(),
                savedReplacement.getStatus(),
                savedReplacement.getExpiresAt(),
                savedReplacement.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public void revoke(RevokeServiceCredentialCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_CREDENTIALS
        );
        ensureProjectActive(access);

        MonitoredService service = serviceRepository.findByIdAndProjectId(
                        ServiceId.of(command.serviceId()), command.projectId())
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));

        ServiceCredential credential = credentialRepository
                .findByIdAndServiceIdForUpdate(command.credentialId(), service.getId())
                .orElseThrow(() -> new CredentialNotFoundException("Service credential not found"));

        if (credential.isRevoked()) {
            return; // Idempotent revocation
        }

        Instant now = Instant.now(clock);
        credential.revoke(now);
        credentialRepository.update(credential);

        auditUseCase.record(
                command.actingUserId(),
                command.projectId(),
                service.getId().value(),
                ResourceAuditAction.SERVICE_CREDENTIAL_REVOKED,
                "SERVICE_CREDENTIAL",
                credential.getId(),
                AuditOutcome.SUCCESS,
                Map.of("displayPrefix", credential.getDisplayPrefix())
        );

        eventPublisher.publish(new ServiceCredentialRevoked(
                UUID.randomUUID(), command.projectId(), service.getId().value(),
                credential.getId(), command.actingUserId(), now
        ));
    }

    private Instant computeExpiration(Integer requestedDays, Instant now) {
        int days = requestedDays != null ? requestedDays : policyPort.defaultExpirationDays();
        if (days < 1 || days > policyPort.maxExpirationDays()) {
            throw new InvalidServiceInputException(
                    "expiresInDays must be between 1 and " + policyPort.maxExpirationDays()
            );
        }
        return now.plus(days, ChronoUnit.DAYS);
    }

    private void ensureProjectActive(ProjectAccessContext access) {
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow credential modifications");
        }
    }
}
