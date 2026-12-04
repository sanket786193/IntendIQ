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
import com.incidentiq.auth.application.command.ChangePasswordCommand;
import com.incidentiq.auth.application.command.LogoutCommand;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.application.usecase.ChangePasswordService;
import com.incidentiq.auth.application.usecase.LogoutService;
import com.incidentiq.auth.domain.exception.InvalidCredentialsException;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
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
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class LogoutAndChangePasswordServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private RefreshTokenRepositoryPort refreshTokenRepository;
    @Mock
    private TokenProviderPort tokenProvider;
    @Mock
    private UserAccountManagementPort userAccountPort;
    @Mock
    private PasswordEncoderPort passwordEncoder;
    @Mock
    private RecordAuthAuditUseCase auditUseCase;

    private LogoutService logoutService;
    private ChangePasswordService changePasswordService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        logoutService = new LogoutService(refreshTokenRepository, tokenProvider, auditUseCase, clock);
        changePasswordService = new ChangePasswordService(
                userAccountPort, passwordEncoder, refreshTokenRepository, auditUseCase, clock
        );
    }

    @Test
    void logoutRevokesOwnTokenFamilyAndRejectsCrossUserRevocation() {
        UserId owner = UserId.generate();
        UserId attacker = UserId.generate();
        UUID familyId = UUID.randomUUID();
        RefreshToken token = RefreshToken.issueNew(
                owner, "token-hash", familyId, FIXED_NOW.plus(Duration.ofDays(7)), FIXED_NOW
        );

        when(tokenProvider.hashRefreshToken("raw-token")).thenReturn("token-hash");
        when(refreshTokenRepository.findByTokenHash("token-hash")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> logoutService.logout(new LogoutCommand(attacker, "raw-token")))
                .isInstanceOf(AccessDeniedException.class);

        logoutService.logout(new LogoutCommand(owner, "raw-token"));
        verify(refreshTokenRepository).revokeFamily(familyId, FIXED_NOW);
        verify(auditUseCase).record(eq(owner.value()), eq(AuthAuditEventType.LOGOUT_SUCCEEDED),
                eq(AuditOutcome.SUCCESS), any(), any());
    }

    @Test
    void changePasswordVerifiesCurrentPasswordAndRevokesAllRefreshTokens() {
        User user = User.register("John", "Doe", Email.of("john@example.com"), "old-hash", FIXED_NOW.minusSeconds(60));
        when(userAccountPort.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-passphrase-123", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("new-passphrase-456", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("new-passphrase-456")).thenReturn("new-hash");
        when(userAccountPort.updateUser(any())).thenAnswer(inv -> inv.getArgument(0));

        changePasswordService.changePassword(new ChangePasswordCommand(
                user.getId(), "old-passphrase-123", "new-passphrase-456"
        ));

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(refreshTokenRepository).revokeAllForUser(user.getId(), FIXED_NOW);
        verify(auditUseCase).record(eq(user.getId().value()), eq(AuthAuditEventType.PASSWORD_CHANGED),
                eq(AuditOutcome.SUCCESS), any(), any());
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        User user = User.register("John", "Doe", Email.of("john@example.com"), "old-hash", FIXED_NOW);
        when(userAccountPort.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-current", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> changePasswordService.changePassword(new ChangePasswordCommand(
                user.getId(), "wrong-current", "new-passphrase-456"
        ))).isInstanceOf(InvalidCredentialsException.class);
    }
}
