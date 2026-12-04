package com.incidentiq.auth.domain.model;

import com.incidentiq.user.domain.model.UserId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity representing an opaque refresh token bound to a user and token family.
 * Only the cryptographic hash of the token is persisted.
 */
public final class RefreshToken {

    private final UUID id;
    private final UserId userId;
    private final String tokenHash;
    private final UUID familyId;
    private final Instant expiresAt;
    private final Instant createdAt;
    private Instant usedAt;
    private Instant revokedAt;
    private UUID replacedByTokenId;

    private RefreshToken(
            UUID id,
            UserId userId,
            String tokenHash,
            UUID familyId,
            Instant expiresAt,
            Instant createdAt,
            Instant usedAt,
            Instant revokedAt,
            UUID replacedByTokenId
    ) {
        this.id = Objects.requireNonNull(id, "RefreshToken id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("tokenHash must not be blank");
        }
        this.tokenHash = tokenHash;
        this.familyId = Objects.requireNonNull(familyId, "familyId must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.usedAt = usedAt;
        this.revokedAt = revokedAt;
        this.replacedByTokenId = replacedByTokenId;
    }

    public static RefreshToken issueNew(
            UserId userId,
            String tokenHash,
            UUID familyId,
            Instant expiresAt,
            Instant now
    ) {
        return new RefreshToken(
                UUID.randomUUID(),
                userId,
                tokenHash,
                familyId,
                expiresAt,
                now,
                null,
                null,
                null
        );
    }

    public static RefreshToken reconstitute(
            UUID id,
            UserId userId,
            String tokenHash,
            UUID familyId,
            Instant expiresAt,
            Instant createdAt,
            Instant usedAt,
            Instant revokedAt,
            UUID replacedByTokenId
    ) {
        return new RefreshToken(
                id, userId, tokenHash, familyId, expiresAt,
                createdAt, usedAt, revokedAt, replacedByTokenId
        );
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isActive(Instant now) {
        return !isExpired(now) && !isRevoked() && !isUsed();
    }

    public void markUsed(UUID replacementTokenId, Instant now) {
        this.usedAt = Objects.requireNonNull(now, "usedAt must not be null");
        this.replacedByTokenId = Objects.requireNonNull(replacementTokenId, "replacementTokenId must not be null");
    }

    public void revoke(Instant now) {
        if (this.revokedAt == null) {
            this.revokedAt = Objects.requireNonNull(now, "revokedAt must not be null");
        }
    }

    public UUID getId() {
        return id;
    }

    public UserId getUserId() {
        return userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public UUID getReplacedByTokenId() {
        return replacedByTokenId;
    }
}
