package com.incidentiq.auth.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.command.LoginCommand;
import com.incidentiq.auth.application.port.in.LoginUseCase;
import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.auth.application.port.out.PasswordEncoderPort;
import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.domain.exception.InvalidCredentialsException;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.auth.domain.model.TokenPair;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.domain.exception.AccountDisabledException;
import com.incidentiq.user.domain.exception.AccountLockedException;
import com.incidentiq.user.domain.exception.InvalidEmailException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticates users with rate-limiting, constant-behavior generic credential errors,
 * status verification, Argon2id hash upgrades, JWT access tokens, and opaque refresh tokens.
 */
@Service
public class LoginService implements LoginUseCase {

    private static final String GENERIC_AUTH_ERROR = "Invalid authentication credentials";
    // Pre-computed dummy Argon2id hash format used only to equalize timing when email does not exist.
    private static final String DUMMY_ARGON2_HASH =
            "$argon2id$v=19$m=16384,t=2,p=1$AAAAAAAAAAAAAAAAAAAAAA$AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";

    private final UserAccountManagementPort userAccountPort;
    private final PasswordEncoderPort passwordEncoder;
    private final TokenProviderPort tokenProvider;
    private final RefreshTokenRepositoryPort refreshTokenRepository;
    private final AuthRateLimiterPort rateLimiter;
    private final RecordAuthAuditUseCase auditUseCase;
    private final Clock clock;

    public LoginService(
            UserAccountManagementPort userAccountPort,
            PasswordEncoderPort passwordEncoder,
            TokenProviderPort tokenProvider,
            RefreshTokenRepositoryPort refreshTokenRepository,
            AuthRateLimiterPort rateLimiter,
            RecordAuthAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.userAccountPort = userAccountPort;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
        this.rateLimiter = rateLimiter;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AuthTokensResult login(LoginCommand command) {
        if (command.password() == null || command.password().isBlank()) {
            throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
        }

        Email email;
        try {
            email = Email.of(command.email());
        } catch (InvalidEmailException ex) {
            rateLimiter.checkLoginLimit(command.clientIp(), "");
            rateLimiter.recordFailedLogin(command.clientIp(), "");
            auditUseCase.record(null, AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
                    Map.of("reason", "malformed_identifier"));
            throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
        }

        rateLimiter.checkLoginLimit(command.clientIp(), email.value());

        User user = userAccountPort.findByEmail(email).orElse(null);
        if (user == null) {
            passwordEncoder.matches(command.password(), DUMMY_ARGON2_HASH);
            rateLimiter.recordFailedLogin(command.clientIp(), email.value());
            auditUseCase.record(null, AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
                    Map.of("reason", "unknown_account"));
            throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
        }

        if (!passwordEncoder.matches(command.password(), user.getPasswordHash())) {
            rateLimiter.recordFailedLogin(command.clientIp(), email.value());
            auditUseCase.record(user.getId().value(), AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
                    Map.of("reason", "invalid_password"));
            throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
        }

        // Check account status only AFTER password verification so account status is never leaked to unauthenticated callers.
        if (user.getStatus() == UserStatus.DISABLED) {
            auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_DISABLED, AuditOutcome.DENIED, null,
                    Map.of("action", "login"));
            throw new AccountDisabledException("Account is disabled");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_LOCKED, AuditOutcome.DENIED, null,
                    Map.of("action", "login"));
            throw new AccountLockedException("Account is locked");
        }

        rateLimiter.resetFailedLogin(command.clientIp(), email.value());

        Instant now = Instant.now(clock);
        if (passwordEncoder.upgradeEncoding(user.getPasswordHash())) {
            user.changePassword(passwordEncoder.encode(command.password()), now);
        }
        user.recordSuccessfulLogin(now);
        userAccountPort.updateUser(user);

        String accessToken = tokenProvider.generateAccessToken(user);
        String rawRefreshToken = tokenProvider.generateOpaqueRefreshToken();
        String refreshTokenHash = tokenProvider.hashRefreshToken(rawRefreshToken);

        RefreshToken refreshToken = RefreshToken.issueNew(
                user.getId(),
                refreshTokenHash,
                UUID.randomUUID(),
                now.plus(tokenProvider.getRefreshTokenExpiration()),
                now
        );
        refreshTokenRepository.save(refreshToken);

        auditUseCase.record(
                user.getId().value(),
                AuthAuditEventType.LOGIN_SUCCEEDED,
                AuditOutcome.SUCCESS,
                null,
                Map.of("familyId", refreshToken.getFamilyId().toString())
        );

        TokenPair pair = new TokenPair(
                accessToken,
                rawRefreshToken,
                tokenProvider.getAccessTokenExpirationSeconds()
        );
        return AuthTokensResult.from(pair);
    }
}
