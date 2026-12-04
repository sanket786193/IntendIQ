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
import com.incidentiq.auth.application.command.LoginCommand;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.application.usecase.LoginService;
import com.incidentiq.auth.domain.exception.InvalidCredentialsException;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.AccountDisabledException;
import com.incidentiq.user.domain.exception.AccountLockedException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private UserAccountManagementPort userAccountPort;
    @Mock
    private PasswordEncoderPort passwordEncoder;
    @Mock
    private TokenProviderPort tokenProvider;
    @Mock
    private RefreshTokenRepositoryPort refreshTokenRepository;
    @Mock
    private AuthRateLimiterPort rateLimiter;
    @Mock
    private RecordAuthAuditUseCase auditUseCase;

    private LoginService service;

    @BeforeEach
    void setUp() {
        service = new LoginService(
                userAccountPort,
                passwordEncoder,
                tokenProvider,
                refreshTokenRepository,
                rateLimiter,
                auditUseCase,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void authenticatesActiveUserIssuesTokensAndHashesRefreshToken() {
        User user = User.register("John", "Doe", Email.of("john@example.com"), "$argon2id$hash", FIXED_NOW.minusSeconds(60));
        when(userAccountPort.findByEmail(Email.of("john@example.com"))).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("my-passphrase-123", "$argon2id$hash")).thenReturn(true);
        when(passwordEncoder.upgradeEncoding("$argon2id$hash")).thenReturn(false);
        when(userAccountPort.updateUser(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tokenProvider.generateAccessToken(user)).thenReturn("signed-jwt");
        when(tokenProvider.generateOpaqueRefreshToken()).thenReturn("raw-refresh-token");
        when(tokenProvider.hashRefreshToken("raw-refresh-token")).thenReturn("sha256-refresh-hash");
        when(tokenProvider.getRefreshTokenExpiration()).thenReturn(Duration.ofDays(7));
        when(tokenProvider.getAccessTokenExpirationSeconds()).thenReturn(900L);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthTokensResult result = service.login(new LoginCommand("john@example.com", "my-passphrase-123", "10.0.0.1"));

        assertThat(result.accessToken()).isEqualTo("signed-jwt");
        assertThat(result.refreshToken()).isEqualTo("raw-refresh-token");
        assertThat(result.tokenType()).isEqualTo("Bearer");
        assertThat(result.expiresIn()).isEqualTo(900L);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getTokenHash()).isEqualTo("sha256-refresh-hash");
        assertThat(tokenCaptor.getValue().getExpiresAt()).isEqualTo(FIXED_NOW.plus(Duration.ofDays(7)));

        verify(rateLimiter).resetFailedLogin("10.0.0.1", "john@example.com");
        verify(auditUseCase).record(eq(user.getId().value()), eq(AuthAuditEventType.LOGIN_SUCCEEDED),
                eq(AuditOutcome.SUCCESS), any(), any());
    }

    @Test
    void unknownUserAndWrongPasswordReturnIdenticalGenericError() {
        when(userAccountPort.findByEmail(Email.of("missing@example.com"))).thenReturn(Optional.empty());
        when(passwordEncoder.matches(eq("wrong-passphrase"), any())).thenReturn(false);

        User existing = User.register("Jane", "Doe", Email.of("jane@example.com"), "$argon2id$hash", FIXED_NOW);
        when(userAccountPort.findByEmail(Email.of("jane@example.com"))).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.login(new LoginCommand("missing@example.com", "wrong-passphrase", "10.0.0.1")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid authentication credentials");

        assertThatThrownBy(() -> service.login(new LoginCommand("jane@example.com", "wrong-passphrase", "10.0.0.1")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid authentication credentials");

        verify(rateLimiter).recordFailedLogin("10.0.0.1", "missing@example.com");
        verify(rateLimiter).recordFailedLogin("10.0.0.1", "jane@example.com");
    }

    @Test
    void disabledAndLockedAccountsAreRejectedAfterPasswordVerification() {
        User disabled = User.reconstitute(
                UserId.generate(), "A", "B", Email.of("dis@example.com"), "hash",
                UserStatus.DISABLED, Set.of(Role.USER), null, FIXED_NOW, FIXED_NOW, 0L
        );
        when(userAccountPort.findByEmail(Email.of("dis@example.com"))).thenReturn(Optional.of(disabled));
        when(passwordEncoder.matches("passphrase-123", "hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginCommand("dis@example.com", "passphrase-123", "10.0.0.1")))
                .isInstanceOf(AccountDisabledException.class);

        User locked = User.reconstitute(
                UserId.generate(), "A", "B", Email.of("lock@example.com"), "hash",
                UserStatus.LOCKED, Set.of(Role.USER), null, FIXED_NOW, FIXED_NOW, 0L
        );
        when(userAccountPort.findByEmail(Email.of("lock@example.com"))).thenReturn(Optional.of(locked));

        assertThatThrownBy(() -> service.login(new LoginCommand("lock@example.com", "passphrase-123", "10.0.0.1")))
                .isInstanceOf(AccountLockedException.class);
    }
}
