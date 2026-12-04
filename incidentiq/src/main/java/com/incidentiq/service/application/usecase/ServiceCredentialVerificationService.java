package com.incidentiq.service.application.usecase;

import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.service.application.port.in.VerifyServiceCredentialUseCase;
import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort;
import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort.ParsedApiKey;
import com.incidentiq.service.application.port.out.ServiceCredentialRepositoryPort;
import com.incidentiq.service.application.port.out.ServiceRepositoryPort;
import com.incidentiq.service.application.result.VerifiedServiceCredential;
import com.incidentiq.service.domain.exception.InvalidServiceCredentialException;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceCredential;
import com.incidentiq.service.domain.model.ServiceStatus;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies service ingestion API keys for future ingestion authentication.
 * Rejects invalid, expired, or revoked credentials as well as disabled/archived services
 * and services belonging to archived projects.
 */
@Service
public class ServiceCredentialVerificationService implements VerifyServiceCredentialUseCase {

    private static final String INVALID_CREDENTIAL_MSG = "Invalid or inactive service credential";

    private final ServiceCredentialCryptoPort cryptoPort;
    private final ServiceCredentialRepositoryPort credentialRepository;
    private final ServiceRepositoryPort serviceRepository;
    private final ProjectAccessPort projectAccessPort;
    private final Clock clock;

    public ServiceCredentialVerificationService(
            ServiceCredentialCryptoPort cryptoPort,
            ServiceCredentialRepositoryPort credentialRepository,
            ServiceRepositoryPort serviceRepository,
            ProjectAccessPort projectAccessPort,
            Clock clock
    ) {
        this.cryptoPort = cryptoPort;
        this.credentialRepository = credentialRepository;
        this.serviceRepository = serviceRepository;
        this.projectAccessPort = projectAccessPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public VerifiedServiceCredential verify(String rawApiKey) {
        ParsedApiKey parsed = cryptoPort.parseApiKey(rawApiKey)
                .orElseThrow(() -> new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG));

        ServiceCredential credential = credentialRepository.findByKeyIdentifier(parsed.keyIdentifier())
                .orElseThrow(() -> new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG));

        if (!cryptoPort.matchesSecret(parsed.rawSecret(), credential.getSecretHash())) {
            throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
        }

        Instant now = Instant.now(clock);
        if (!credential.isUsable(now)) {
            throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
        }

        MonitoredService service = serviceRepository.findById(credential.getServiceId())
                .orElseThrow(() -> new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG));

        if (service.getStatus() != ServiceStatus.ACTIVE) {
            throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
        }

        ProjectStatus projectStatus = projectAccessPort.findProjectStatus(service.getProjectId())
                .orElseThrow(() -> new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG));

        if (projectStatus != ProjectStatus.ACTIVE) {
            throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
        }

        Instant threshold = now.minusSeconds(60);
        if (credential.getLastUsedAt() == null || credential.getLastUsedAt().isBefore(threshold)) {
            credentialRepository.touchLastUsedIfOlderThan(credential.getId(), now, threshold);
        }

        return new VerifiedServiceCredential(
                credential.getId(),
                service.getId().value(),
                service.getProjectId(),
                service.getEnvironment()
        );
    }
}
