package com.incidentiq.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.RefreshTokenCommand;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.application.usecase.RefreshTokenService;
import com.incidentiq.auth.domain.exception.InvalidRefreshTokenException;
import com.incidentiq.auth.domain.exception.RefreshTokenExpiredException;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import java.time.Clock;
import java.time.Duration;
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
class RefreshTokenServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private RefreshTokenRepositoryPort refreshTokenRepository;
    @Mock
    private UserAccountManagementPort userAccountPort;
    @Mock
    private TokenProviderPort tokenProvider;
    @Mock
    private AuthRateLimiterPort rateLimiter;
    @Mock
    private RecordAuthAuditUseCase auditUseCase;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(
                refreshTokenRepository,
                userAccountPort,
                tokenProvider,
                rateLimiter,
                auditUseCase,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void rotatesRefreshTokenAndPreservesFamilyAbsoluteExpiration() {
        User user = User.register("John", "Doe", Email.of("john@example.com"), "hash", FIXED_NOW.minusSeconds(3600));
        UUID familyId = UUID.randomUUID();
        Instant familyExpiresAt = FIXED_NOW.plus(Duration.ofDays(5));

        RefreshToken existing = RefreshToken.issueNew(
                user.getId(), "old-hash", familyId, familyExpiresAt, FIXED_NOW.minusSeconds(300)
        );

        when(tokenProvider.hashRefreshToken("old-raw")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("old-hash")).thenReturn(Optional.of(existing));
        when(userAccountPort.findById(user.getId())).thenReturn(Optional.of(user));
        when(tokenProvider.generateOpaqueRefreshToken()).thenReturn("new-raw");
        when(tokenProvider.hashRefreshToken("new-raw")).thenReturn("new-hash");
        when(tokenProvider.generateAccessToken(user)).thenReturn("new-jwt");
        when(tokenProvider.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthTokensResult result = service.refresh(new RefreshTokenCommand("old-raw", "127.0.0.1"));

        assertThat(result.accessToken()).isEqualTo("new-jwt");
        assertThat(result.refreshToken()).isEqualTo("new-raw");
        assertThat(existing.isUsed()).isTrue();
        assertThat(existing.getReplacedByTokenId()).isNotNull();
        verify(auditUseCase).record(eq(user.getId().value()), eq(AuthAuditEventType.TOKEN_REFRESHED),
                eq(AuditOutcome.SUCCESS), any(), any());
    }

    @Test
    void detectsReuseOfConsumedTokenAndRevokesEntireFamily() {
        UUID familyId = UUID.randomUUID();
        User user = User.register("John", "Doe", Email.of("john@example.com"), "hash", FIXED_NOW.minusSeconds(3600));
        RefreshToken consumed = RefreshToken.reconstitute(
                UUID.randomUUID(), user.getId(), "consumed-hash", familyId,
                FIXED_NOW.plus(Duration.ofDays(5)), FIXED_NOW.minusSeconds(300),
                FIXED_NOW.minusSeconds(60), null, UUID.randomUUID()
        );

        when(tokenProvider.hashRefreshToken("consumed-raw")).thenReturn("consumed-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("consumed-hash")).thenReturn(Optional.of(consumed));

        assertThatThrownBy(() -> service.refresh(new RefreshTokenCommand("consumed-raw", "127.0.0.1")))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("reuse");

        verify(refreshTokenRepository).revokeFamily(familyId, FIXED_NOW);
        verify(auditUseCase).record(eq(user.getId().value()), eq(AuthAuditEventType.REFRESH_TOKEN_REUSE_DETECTED),
                eq(AuditOutcome.FAILURE), any(), any());
    }

    @Test
    void rejectsExpiredRefreshToken() {
        User user = User.register("John", "Doe", Email.of("john@example.com"), "hash", FIXED_NOW.minusSeconds(3600));
        RefreshToken expired = RefreshToken.issueNew(
                user.getId(), "expired-hash", UUID.randomUUID(), FIXED_NOW.minusSeconds(1), FIXED_NOW.minusSeconds(600)
        );

        when(tokenProvider.hashRefreshToken("expired-raw")).thenReturn("expired-hash");
        when(refreshTokenRepository.findByTokenHashForUpdate("expired-hash")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.refresh(new RefreshTokenCommand("expired-raw", "127.0.0.1")))
                .isInstanceOf(RefreshTokenExpiredException.class);
        assertThat(expired.isRevoked()).isTrue();
    }
}
