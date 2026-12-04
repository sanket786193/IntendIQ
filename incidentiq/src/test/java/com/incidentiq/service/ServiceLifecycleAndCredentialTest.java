package com.incidentiq.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.service.application.command.GenerateServiceCredentialCommand;
import com.incidentiq.service.application.command.RegisterServiceCommand;
import com.incidentiq.service.application.command.RevokeServiceCredentialCommand;
import com.incidentiq.service.application.command.RotateServiceCredentialCommand;
import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort;
import com.incidentiq.service.application.port.out.ServiceCredentialPolicyPort;
import com.incidentiq.service.application.port.out.ServiceCredentialRepositoryPort;
import com.incidentiq.service.application.port.out.ServiceEventPublisherPort;
import com.incidentiq.service.application.port.out.ServiceRepositoryPort;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;
import com.incidentiq.service.application.result.ServiceResult;
import com.incidentiq.service.application.result.VerifiedServiceCredential;
import com.incidentiq.service.application.usecase.ServiceCredentialService;
import com.incidentiq.service.application.usecase.ServiceCredentialVerificationService;
import com.incidentiq.service.application.usecase.ServiceLifecycleService;
import com.incidentiq.service.domain.exception.CredentialAlreadyRevokedException;
import com.incidentiq.service.domain.exception.CredentialLimitExceededException;
import com.incidentiq.service.domain.exception.DuplicateServiceException;
import com.incidentiq.service.domain.exception.InvalidServiceCredentialException;
import com.incidentiq.service.domain.exception.InvalidServiceStatusException;
import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceId;
import com.incidentiq.service.domain.model.ServiceStatus;
import com.incidentiq.service.infrastructure.credential.SecureServiceCredentialCryptoAdapter;
import com.incidentiq.service.infrastructure.credential.ServiceCredentialProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServiceLifecycleAndCredentialTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private ProjectAccessPort projectAccessPort;
    @Mock
    private ServiceRepositoryPort serviceRepository;
    @Mock
    private ServiceCredentialRepositoryPort credentialRepository;
    @Mock
    private RecordResourceAuditUseCase auditUseCase;
    @Mock
    private ServiceEventPublisherPort eventPublisher;

    private ServiceCredentialCryptoPort cryptoPort;
    private ServiceLifecycleService serviceLifecycle;
    private ServiceCredentialService credentialService;
    private ServiceCredentialVerificationService verificationService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        ServiceCredentialProperties props = new ServiceCredentialProperties();
        cryptoPort = new SecureServiceCredentialCryptoAdapter(props);
        ServiceCredentialPolicyPort policyPort = new ServiceCredentialPolicyPort() {
            @Override
            public int maxActivePerService() {
                return 2;
            }

            @Override
            public int defaultExpirationDays() {
                return 90;
            }

            @Override
            public int maxExpirationDays() {
                return 365;
            }
        };

        serviceLifecycle = new ServiceLifecycleService(
                projectAccessPort, serviceRepository, auditUseCase, eventPublisher, clock
        );
        credentialService = new ServiceCredentialService(
                projectAccessPort, serviceRepository, credentialRepository,
                cryptoPort, policyPort, auditUseCase, eventPublisher, clock
        );
        verificationService = new ServiceCredentialVerificationService(
                cryptoPort, credentialRepository, serviceRepository, projectAccessPort, clock
        );
    }

    @Test
    void registersServiceAcrossEnvironmentsAndRejectsDuplicatesOrArchivedProject() {
        UUID projectId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(projectAccessPort.requireAccess(projectId, userId, ProjectPermission.REGISTER_SERVICE))
                .thenReturn(new ProjectAccessContext(projectId, ProjectStatus.ACTIVE, ProjectRole.MAINTAINER));
        when(serviceRepository.existsByProjectAndSlugAndEnvironment(projectId, "order-service", ServiceEnvironment.PRODUCTION))
                .thenReturn(false);
        when(serviceRepository.saveNew(any())).thenAnswer(inv -> inv.getArgument(0));

        ServiceResult result = serviceLifecycle.register(new RegisterServiceCommand(
                projectId, userId, "Order Service", "Handles orders",
                ServiceEnvironment.PRODUCTION, "Java 21, Spring Boot", "1.0.0"
        ));

        assertThat(result.slug()).isEqualTo("order-service");
        assertThat(result.status()).isEqualTo(ServiceStatus.ACTIVE);

        when(serviceRepository.existsByProjectAndSlugAndEnvironment(projectId, "order-service", ServiceEnvironment.PRODUCTION))
                .thenReturn(true);
        assertThatThrownBy(() -> serviceLifecycle.register(new RegisterServiceCommand(
                projectId, userId, "Order Service", null,
                ServiceEnvironment.PRODUCTION, null, null
        ))).isInstanceOf(DuplicateServiceException.class);

        when(projectAccessPort.requireAccess(projectId, userId, ProjectPermission.REGISTER_SERVICE))
                .thenReturn(new ProjectAccessContext(projectId, ProjectStatus.ARCHIVED, ProjectRole.OWNER));
        assertThatThrownBy(() -> serviceLifecycle.register(new RegisterServiceCommand(
                projectId, userId, "Payment Service", null,
                ServiceEnvironment.PRODUCTION, null, null
        ))).isInstanceOf(ProjectArchivedException.class);
    }

    @Test
    void enforcesValidServiceStatusTransitions() {
        MonitoredService service = MonitoredService.register(
                UUID.randomUUID(), "Payment Service", null,
                ServiceEnvironment.PRODUCTION, "Java 21", "1.0.0", UUID.randomUUID(), FIXED_NOW
        );

        assertThatThrownBy(() -> service.enable(FIXED_NOW.plusSeconds(10)))
                .isInstanceOf(InvalidServiceStatusException.class);

        service.disable(FIXED_NOW.plusSeconds(10));
        assertThat(service.getStatus()).isEqualTo(ServiceStatus.DISABLED);

        service.enable(FIXED_NOW.plusSeconds(20));
        assertThat(service.getStatus()).isEqualTo(ServiceStatus.ACTIVE);

        service.archive(FIXED_NOW.plusSeconds(30));
        assertThat(service.getStatus()).isEqualTo(ServiceStatus.ARCHIVED);

        assertThatThrownBy(() -> service.enable(FIXED_NOW.plusSeconds(40)))
                .isInstanceOf(InvalidServiceStatusException.class);
    }

    @Test
    void generatesHashesRotatesRevokesAndVerifiesServiceCredentials() {
        UUID projectId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MonitoredService service = MonitoredService.register(
                projectId, "Payment Service", null,
                ServiceEnvironment.PRODUCTION, "Java 21", "1.0.0", userId, FIXED_NOW
        );
        UUID serviceId = service.getId().value();

        when(projectAccessPort.requireAccess(projectId, userId, ProjectPermission.MANAGE_CREDENTIALS))
                .thenReturn(new ProjectAccessContext(projectId, ProjectStatus.ACTIVE, ProjectRole.OWNER));
        when(serviceRepository.findByIdAndProjectIdForUpdate(service.getId(), projectId))
                .thenReturn(Optional.of(service));
        when(credentialRepository.countByServiceIdAndStatus(service.getId(), CredentialStatus.ACTIVE))
                .thenReturn(0L);
        when(credentialRepository.saveNew(any())).thenAnswer(inv -> inv.getArgument(0));

        GeneratedServiceCredentialResult created = credentialService.generate(
                new GenerateServiceCredentialCommand(projectId, serviceId, userId, "Prod key", 90)
        );
        assertThat(created.apiKey()).startsWith("iiq_prod_");
        assertThat(created.apiKey()).contains(".");
        assertThat(created.maskedKey()).endsWith("****");

        // Verify active credential succeeds
        ServiceCredentialCryptoPort.ParsedApiKey parsed = cryptoPort.parseApiKey(created.apiKey()).orElseThrow();
        String hash = ((SecureServiceCredentialCryptoAdapter) cryptoPort).hashSecret(parsed.rawSecret());
        ServiceCredential stored = ServiceCredential.reconstitute(
                created.credentialId(), service.getId(), parsed.keyIdentifier(), hash,
                created.maskedKey(), "Prod key", CredentialStatus.ACTIVE,
                userId, FIXED_NOW, FIXED_NOW.plusSeconds(86400), null, null, null
        );
        when(credentialRepository.findByKeyIdentifier(parsed.keyIdentifier())).thenReturn(Optional.of(stored));
        when(serviceRepository.findById(service.getId())).thenReturn(Optional.of(service));
        when(projectAccessPort.findProjectStatus(projectId)).thenReturn(Optional.of(ProjectStatus.ACTIVE));

        VerifiedServiceCredential verified = verificationService.verify(created.apiKey());
        assertThat(verified.serviceId()).isEqualTo(serviceId);
        assertThat(verified.environment()).isEqualTo(ServiceEnvironment.PRODUCTION);

        // Disabled service rejected by verification
        service.disable(FIXED_NOW.plusSeconds(10));
        assertThatThrownBy(() -> verificationService.verify(created.apiKey()))
                .isInstanceOf(InvalidServiceCredentialException.class);
        service.enable(FIXED_NOW.plusSeconds(20));

        // Archived project rejected by verification
        when(projectAccessPort.findProjectStatus(projectId)).thenReturn(Optional.of(ProjectStatus.ARCHIVED));
        assertThatThrownBy(() -> verificationService.verify(created.apiKey()))
                .isInstanceOf(InvalidServiceCredentialException.class);

        // Expired credential rejected
        ServiceCredential expired = ServiceCredential.reconstitute(
                created.credentialId(), service.getId(), parsed.keyIdentifier(), hash,
                created.maskedKey(), "Prod key", CredentialStatus.ACTIVE,
                userId, FIXED_NOW.minusSeconds(120), FIXED_NOW.minusSeconds(1), null, null, null
        );
        when(credentialRepository.findByKeyIdentifier(parsed.keyIdentifier())).thenReturn(Optional.of(expired));
        assertThatThrownBy(() -> verificationService.verify(created.apiKey()))
                .isInstanceOf(InvalidServiceCredentialException.class);

        // Rotation revokes old and creates replacement
        when(credentialRepository.findByIdAndServiceIdForUpdate(created.credentialId(), service.getId()))
                .thenReturn(Optional.of(stored));
        when(credentialRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));
        GeneratedServiceCredentialResult rotated = credentialService.rotate(
                new RotateServiceCredentialCommand(projectId, serviceId, created.credentialId(), userId, 30)
        );
        assertThat(stored.isRevoked()).isTrue();
        assertThat(rotated.apiKey()).isNotEqualTo(created.apiKey());

        // Rotating an already revoked credential is rejected
        assertThatThrownBy(() -> credentialService.rotate(
                new RotateServiceCredentialCommand(projectId, serviceId, created.credentialId(), userId, 30)
        )).isInstanceOf(CredentialAlreadyRevokedException.class);

        // Idempotent revocation
        when(serviceRepository.findByIdAndProjectId(service.getId(), projectId))
                .thenReturn(Optional.of(service));
        credentialService.revoke(new RevokeServiceCredentialCommand(projectId, serviceId, created.credentialId(), userId));
        assertThat(stored.isRevoked()).isTrue();

        // Active limit enforcement
        when(credentialRepository.countByServiceIdAndStatus(service.getId(), CredentialStatus.ACTIVE))
                .thenReturn(2L);
        assertThatThrownBy(() -> credentialService.generate(
                new GenerateServiceCredentialCommand(projectId, serviceId, userId, "Third key", 90)
        )).isInstanceOf(CredentialLimitExceededException.class);
    }
}
