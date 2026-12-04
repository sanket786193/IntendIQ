package com.incidentiq.service.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity representing an API ingestion credential associated with one {@link MonitoredService}.
 * Only the public identifier, masked prefix, and cryptographic hash of the secret are stored.
 */
public final class ServiceCredential {

    private final UUID id;
    private final ServiceId serviceId;
    private final String keyIdentifier;
    private final String secretHash;
    private final String displayPrefix;
    private final String name;
    private CredentialStatus status;
    private final UUID createdBy;
    private final Instant createdAt;
    private final Instant expiresAt;
    private Instant revokedAt;
    private Instant lastUsedAt;
    private final UUID rotatedFromId;

    private ServiceCredential(
            UUID id,
            ServiceId serviceId,
            String keyIdentifier,
            String secretHash,
            String displayPrefix,
            String name,
            CredentialStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant expiresAt,
            Instant revokedAt,
            Instant lastUsedAt,
            UUID rotatedFromId
    ) {
        this.id = Objects.requireNonNull(id, "Credential id must not be null");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId must not be null");
        this.keyIdentifier = requireNonBlank(keyIdentifier, "keyIdentifier");
        this.secretHash = requireNonBlank(secretHash, "secretHash");
        this.displayPrefix = requireNonBlank(displayPrefix, "displayPrefix");
        this.name = name == null || name.isBlank() ? null : name.trim();
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;
        this.lastUsedAt = lastUsedAt;
        this.rotatedFromId = rotatedFromId;
    }

    public static ServiceCredential issueNew(
            ServiceId serviceId,
            String keyIdentifier,
            String secretHash,
            String displayPrefix,
            String name,
            UUID createdBy,
            Instant now,
            Instant expiresAt,
            UUID rotatedFromId
    ) {
        return new ServiceCredential(
                UUID.randomUUID(),
                serviceId,
                keyIdentifier,
                secretHash,
                displayPrefix,
                name,
                CredentialStatus.ACTIVE,
                createdBy,
                now,
                expiresAt,
                null,
                null,
                rotatedFromId
        );
    }

    public static ServiceCredential reconstitute(
            UUID id,
            ServiceId serviceId,
            String keyIdentifier,
            String secretHash,
            String displayPrefix,
            String name,
            CredentialStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant expiresAt,
            Instant revokedAt,
            Instant lastUsedAt,
            UUID rotatedFromId
    ) {
        return new ServiceCredential(
                id, serviceId, keyIdentifier, secretHash, displayPrefix, name,
                status, createdBy, createdAt, expiresAt, revokedAt, lastUsedAt, rotatedFromId
        );
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public boolean isRevoked() {
        return status == CredentialStatus.REVOKED || revokedAt != null;
    }

    public boolean isUsable(Instant now) {
        return status == CredentialStatus.ACTIVE && revokedAt == null && !isExpired(now);
    }

    public void revoke(Instant now) {
        if (this.status != CredentialStatus.REVOKED) {
            this.status = CredentialStatus.REVOKED;
            this.revokedAt = Objects.requireNonNull(now, "revokedAt must not be null");
        }
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public ServiceId getServiceId() {
        return serviceId;
    }

    public String getKeyIdentifier() {
        return keyIdentifier;
    }

    public String getSecretHash() {
        return secretHash;
    }

    public String getDisplayPrefix() {
        return displayPrefix;
    }

    public String getName() {
        return name;
    }

    public CredentialStatus getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public UUID getRotatedFromId() {
        return rotatedFromId;
    }

    @Override
    public String toString() {
        return "ServiceCredential{id=" + id + ", serviceId=" + serviceId + ", displayPrefix='" + displayPrefix + "', status=" + status + "}";
    }
}
