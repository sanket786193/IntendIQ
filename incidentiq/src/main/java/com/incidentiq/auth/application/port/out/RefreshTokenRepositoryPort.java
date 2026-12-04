package com.incidentiq.auth.application.port.out;

import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.user.domain.model.UserId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound persistence port for refresh token storage, locking, and family revocation.
 */
public interface RefreshTokenRepositoryPort {

    RefreshToken save(RefreshToken refreshToken);

    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void revokeFamily(UUID familyId, Instant revokedAt);

    void revokeAllForUser(UserId userId, Instant revokedAt);
}
