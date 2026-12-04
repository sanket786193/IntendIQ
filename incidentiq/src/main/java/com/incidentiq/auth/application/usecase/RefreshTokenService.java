package com.incidentiq.auth.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.RefreshTokenCommand;
import com.incidentiq.auth.application.port.in.RefreshTokenUseCase;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.domain.exception.InvalidRefreshTokenException;
import com.incidentiq.auth.domain.exception.RefreshTokenExpiredException;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.auth.domain.model.TokenPair;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.AccountDisabledException;
import com.incidentiq.user.domain.exception.AccountLockedException;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Performs atomic refresh token rotation with pessimistic row locking,
 * absolute family lifetime enforcement, and reuse-triggered family revocation.
 *
 * <p>{@code noRollbackFor} ensures that reuse-triggered family revocations are
 * committed even when returning an authentication error.
 */
@Service
public class RefreshTokenService implements RefreshTokenUseCase {

    private final RefreshTokenRepositoryPort refreshTokenRepository;
    private final UserAccountManagementPort userAccountPort;
    private final TokenProviderPort tokenProvider;
    private final AuthRateLimiterPort rateLimiter;
    private final RecordAuthAuditUseCase auditUseCase;
    private final Clock clock;

    public RefreshTokenService(
            RefreshTokenRepositoryPort refreshTokenRepository,
            UserAccountManagementPort userAccountPort,
            TokenProviderPort tokenProvider,
            AuthRateLimiterPort rateLimiter,
            RecordAuthAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userAccountPort = userAccountPort;
        this.tokenProvider = tokenProvider;
        this.rateLimiter = rateLimiter;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(noRollbackFor = {
            InvalidRefreshTokenException.class,
            RefreshTokenExpiredException.class,
            AccountDisabledException.class,
            AccountLockedException.class
    })
    public AuthTokensResult refresh(RefreshTokenCommand command) {
        rateLimiter.checkRefreshLimit(command.clientIp());

        if (command.refreshToken() == null || command.refreshToken().isBlank()) {
            throw new InvalidRefreshTokenException("Refresh token is invalid");
        }

        String tokenHash = tokenProvider.hashRefreshToken(command.refreshToken().trim());
        RefreshToken existingToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid"));

        Instant now = Instant.now(clock);

        if (existingToken.isUsed()) {
            refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
            auditUseCase.record(
                    existingToken.getUserId().value(),
                    AuthAuditEventType.REFRESH_TOKEN_REUSE_DETECTED,
                    AuditOutcome.FAILURE,
                    null,
                    Map.of("familyId", existingToken.getFamilyId().toString())
            );
            throw new InvalidRefreshTokenException("Refresh token reuse detected; session revoked");
        }

        if (existingToken.isRevoked()) {
            throw new InvalidRefreshTokenException("Refresh token has been revoked");
        }

        if (existingToken.isExpired(now)) {
            existingToken.revoke(now);
            refreshTokenRepository.save(existingToken);
            throw new RefreshTokenExpiredException("Refresh token has expired");
        }

        User user = userAccountPort.findById(existingToken.getUserId())
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid"));

        if (user.getStatus() == UserStatus.DISABLED) {
            refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
            auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_DISABLED, AuditOutcome.DENIED, null,
                    Map.of("action", "refresh"));
            throw new AccountDisabledException("Account is disabled");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
            auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_LOCKED, AuditOutcome.DENIED, null,
                    Map.of("action", "refresh"));
            throw new AccountLockedException("Account is locked");
        }

        String newRawRefreshToken = tokenProvider.generateOpaqueRefreshToken();
        String newTokenHash = tokenProvider.hashRefreshToken(newRawRefreshToken);

        // Preserve the original family absolute expiration timestamp (7-day max family lifetime).
        RefreshToken replacement = RefreshToken.issueNew(
                user.getId(),
                newTokenHash,
                existingToken.getFamilyId(),
                existingToken.getExpiresAt(),
                now
        );
        RefreshToken savedReplacement = refreshTokenRepository.save(replacement);

        existingToken.markUsed(savedReplacement.getId(), now);
        refreshTokenRepository.save(existingToken);

        String accessToken = tokenProvider.generateAccessToken(user);

        auditUseCase.record(
                user.getId().value(),
                AuthAuditEventType.TOKEN_REFRESHED,
                AuditOutcome.SUCCESS,
                null,
                Map.of("familyId", existingToken.getFamilyId().toString())
        );

        TokenPair pair = new TokenPair(
                accessToken,
                newRawRefreshToken,
                tokenProvider.getAccessTokenExpirationSeconds()
        );
        return AuthTokensResult.from(pair);
    }
}
