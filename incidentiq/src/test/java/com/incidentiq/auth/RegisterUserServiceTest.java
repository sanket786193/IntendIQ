package com.incidentiq.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.RegisterUserCommand;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.result.RegisteredUserResult;
import com.incidentiq.auth.application.usecase.RegisterUserService;
import com.incidentiq.auth.domain.exception.InvalidPasswordException;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.DuplicateEmailException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegisterUserServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private UserAccountManagementPort userAccountPort;
    @Mock
    private PasswordEncoderPort passwordEncoder;
    @Mock
    private AuthRateLimiterPort rateLimiter;
    @Mock
    private RecordAuthAuditUseCase auditUseCase;

    private RegisterUserService service;

    @BeforeEach
    void setUp() {
        service = new RegisterUserService(
                userAccountPort,
                passwordEncoder,
                rateLimiter,
                auditUseCase,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void registersUserWithNormalizedEmailDefaultUserRoleAndAudit() {
        when(userAccountPort.existsByEmail(Email.of("john@example.com"))).thenReturn(false);
        when(passwordEncoder.encode("correct horse battery staple")).thenReturn("$argon2id$encoded");
        when(userAccountPort.registerNewUser(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        RegisteredUserResult result = service.register(new RegisterUserCommand(
                "John", "Doe", "  JOHN@Example.COM ", "correct horse battery staple", "127.0.0.1"
        ));

        assertThat(result.email()).isEqualTo("john@example.com");
        assertThat(result.roles()).containsExactly("USER");
        assertThat(result.createdAt()).isEqualTo(FIXED_NOW);
        verify(auditUseCase).record(
                eq(result.id()),
                eq(AuthAuditEventType.USER_REGISTERED),
                eq(AuditOutcome.SUCCESS),
                any(),
                any()
        );
    }

    @Test
    void rejectsDuplicateEmailWithoutCreatingUser() {
        when(userAccountPort.existsByEmail(Email.of("john@example.com"))).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterUserCommand(
                "John", "Doe", "john@example.com", "correct horse battery staple", "127.0.0.1"
        ))).isInstanceOf(DuplicateEmailException.class);

        verify(userAccountPort, never()).registerNewUser(any());
    }

    @Test
    void rejectsWeakPassword() {
        assertThatThrownBy(() -> service.register(new RegisterUserCommand(
                "John", "Doe", "john@example.com", "password123456", "127.0.0.1"
        ))).isInstanceOf(InvalidPasswordException.class);

        verify(userAccountPort, never()).registerNewUser(any());
    }
}
