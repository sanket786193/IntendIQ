package com.incidentiq.auth.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.ChangePasswordCommand;
import com.incidentiq.auth.application.port.in.ChangePasswordUseCase;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.domain.exception.InvalidCredentialsException;
import com.incidentiq.auth.domain.exception.InvalidPasswordException;
import com.incidentiq.common.validation.PasswordPolicyValidator;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.UserNotFoundException;
import com.incidentiq.user.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes the authenticated user's password after verifying current credentials and password
 * policy, then revokes all existing refresh token families for the user.
 */
@Service
public class ChangePasswordService implements ChangePasswordUseCase {

    private final UserAccountManagementPort userAccountPort;
    private final PasswordEncoderPort passwordEncoder;
    private final RefreshTokenRepositoryPort refreshTokenRepository;
    private final RecordAuthAuditUseCase auditUseCase;
    private final Clock clock;

    public ChangePasswordService(
            UserAccountManagementPort userAccountPort,
            PasswordEncoderPort passwordEncoder,
            RefreshTokenRepositoryPort refreshTokenRepository,
            RecordAuthAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.userAccountPort = userAccountPort;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordCommand command) {
        User user = userAccountPort.findById(command.userId())
                .orElseThrow(() -> new UserNotFoundException("Authenticated user not found"));

        user.ensureCanAuthenticate();

        if (command.currentPassword() == null
                || !passwordEncoder.matches(command.currentPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Current password is incorrect");
        }

        String policyIssue = PasswordPolicyValidator.validate(command.newPassword(), user.getEmail().value());
        if (policyIssue != null) {
            throw new InvalidPasswordException(policyIssue);
        }

        if (passwordEncoder.matches(command.newPassword(), user.getPasswordHash())) {
            throw new InvalidPasswordException("New password must differ from the current password");
        }

        Instant now = Instant.now(clock);
        user.changePassword(passwordEncoder.encode(command.newPassword()), now);
        userAccountPort.updateUser(user);

        refreshTokenRepository.revokeAllForUser(user.getId(), now);

        auditUseCase.record(
                user.getId().value(),
                AuthAuditEventType.PASSWORD_CHANGED,
                AuditOutcome.SUCCESS,
                null,
                Map.of("sessionsRevoked", true)
        );
    }
}
