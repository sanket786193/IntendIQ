package com.incidentiq.auth.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.RegisterUserCommand;
import com.incidentiq.auth.application.port.in.RegisterUserUseCase;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.result.RegisteredUserResult;
import com.incidentiq.auth.domain.exception.InvalidPasswordException;
import com.incidentiq.common.validation.PasswordPolicyValidator;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.DuplicateEmailException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registers new platform accounts with normalized email, NIST-aligned password policy,
 * Argon2id hashing, and strict {@code USER} default role assignment.
 */
@Service
public class RegisterUserService implements RegisterUserUseCase {

    private final UserAccountManagementPort userAccountPort;
    private final PasswordEncoderPort passwordEncoder;
    private final AuthRateLimiterPort rateLimiter;
    private final RecordAuthAuditUseCase auditUseCase;
    private final Clock clock;

    public RegisterUserService(
            UserAccountManagementPort userAccountPort,
            PasswordEncoderPort passwordEncoder,
            AuthRateLimiterPort rateLimiter,
            RecordAuthAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.userAccountPort = userAccountPort;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegisteredUserResult register(RegisterUserCommand command) {
        Email normalizedEmail = Email.of(command.email());
        rateLimiter.checkRegistrationLimit(command.clientIp(), normalizedEmail.value());

        String passwordIssue = PasswordPolicyValidator.validate(command.password(), normalizedEmail.value());
        if (passwordIssue != null) {
            throw new InvalidPasswordException(passwordIssue);
        }

        if (userAccountPort.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("Unable to register account with the provided email");
        }

        Instant now = Instant.now(clock);
        String passwordHash = passwordEncoder.encode(command.password());
        User user = User.register(command.firstName(), command.lastName(), normalizedEmail, passwordHash, now);
        User savedUser = userAccountPort.registerNewUser(user);

        auditUseCase.record(
                savedUser.getId().value(),
                AuthAuditEventType.USER_REGISTERED,
                AuditOutcome.SUCCESS,
                null,
                Map.of("role", "USER")
        );

        return RegisteredUserResult.from(savedUser);
    }
}
