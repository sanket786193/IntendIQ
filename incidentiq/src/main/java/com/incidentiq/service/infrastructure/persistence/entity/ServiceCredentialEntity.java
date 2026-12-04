package com.incidentiq.service.infrastructure.persistence.entity;

import com.incidentiq.service.domain.model.CredentialStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_credentials")
public class ServiceCredentialEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    @Column(name = "key_identifier", nullable = false, unique = true, length = 100)
    private String keyIdentifier;

    @Column(name = "secret_hash", nullable = false, length = 255)
    private String secretHash;

    @Column(name = "display_prefix", nullable = false, length = 50)
    private String displayPrefix;

    @Column(name = "name", length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private CredentialStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "rotated_from_id")
    private UUID rotatedFromId;

    protected ServiceCredentialEntity() {
    }

    public ServiceCredentialEntity(
            UUID id,
            UUID serviceId,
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
        this.id = id;
        this.serviceId = serviceId;
        this.keyIdentifier = keyIdentifier;
        this.secretHash = secretHash;
        this.displayPrefix = displayPrefix;
        this.name = name;
        this.status = status;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;
        this.lastUsedAt = lastUsedAt;
        this.rotatedFromId = rotatedFromId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getServiceId() {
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

    public void setStatus(CredentialStatus status) {
        this.status = status;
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

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(Instant lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }

    public UUID getRotatedFromId() {
        return rotatedFromId;
    }
}
