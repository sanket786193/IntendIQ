package com.incidentiq.auth.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.LogoutCommand;
import com.incidentiq.auth.application.port.in.LogoutUseCase;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.domain.exception.InvalidRefreshTokenException;
import com.incidentiq.auth.domain.model.RefreshToken;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent logout revoking the targeted refresh token family (or all sessions for an
 * authenticated caller when no token is provided), while preventing cross-user session revocation.
 */
@Service
public class LogoutService implements LogoutUseCase {

    private final RefreshTokenRepositoryPort refreshTokenRepository;
    private final TokenProviderPort tokenProvider;
    private final RecordAuthAuditUseCase auditUseCase;
    private final Clock clock;

    public LogoutService(
            RefreshTokenRepositoryPort refreshTokenRepository,
            TokenProviderPort tokenProvider,
            RecordAuthAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenProvider = tokenProvider;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void logout(LogoutCommand command) {
        Instant now = Instant.now(clock);
        boolean hasToken = command.refreshToken() != null && !command.refreshToken().isBlank();
        boolean isAuthenticated = command.authenticatedUserId() != null;

        if (!isAuthenticated && !hasToken) {
            throw new InvalidRefreshTokenException("Authentication or refresh token is required for logout");
        }

        if (hasToken) {
            String tokenHash = tokenProvider.hashRefreshToken(command.refreshToken().trim());
            Optional<RefreshToken> found = refreshTokenRepository.findByTokenHash(tokenHash);
            if (found.isEmpty()) {
                if (!isAuthenticated) {
                    throw new InvalidRefreshTokenException("Refresh token is invalid");
                }
                // Authenticated caller with an already-gone/unknown token: idempotent success.
                auditUseCase.record(command.authenticatedUserId().value(),
                        AuthAuditEventType.LOGOUT_SUCCEEDED, AuditOutcome.SUCCESS, null,
                        Map.of("scope", "idempotent_noop"));
                return;
            }

            RefreshToken token = found.get();
            if (isAuthenticated && !token.getUserId().equals(command.authenticatedUserId())) {
                auditUseCase.record(command.authenticatedUserId().value(),
                        AuthAuditEventType.ACCESS_DENIED, AuditOutcome.DENIED, null,
                        Map.of("action", "cross_user_logout_attempt"));
                throw new AccessDeniedException("Cannot revoke another user's session");
            }

            refreshTokenRepository.revokeFamily(token.getFamilyId(), now);
            auditUseCase.record(
                    token.getUserId().value(),
                    AuthAuditEventType.LOGOUT_SUCCEEDED,
                    AuditOutcome.SUCCESS,
                    null,
                    Map.of("familyId", token.getFamilyId().toString())
            );
            return;
        }

        refreshTokenRepository.revokeAllForUser(command.authenticatedUserId(), now);
        auditUseCase.record(
                command.authenticatedUserId().value(),
                AuthAuditEventType.LOGOUT_SUCCEEDED,
                AuditOutcome.SUCCESS,
                null,
                Map.of("scope", "all_sessions")
        );
    }
}
