# auth

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Email and password become a token pair. Login spends an Argon2 check even on a missing account. Refresh locks a hashed token and can revoke the family.

LoginService checks password matches and may upgrade encoding. RefreshTokenService.refresh locks by token hash. Verify that reuse persists a defensive action even as the endpoint returns an error. Password verification work depends on algorithm parameters. Family revocation can affect multiple rows.

## Walk the boundary



[LoginService](../../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java)

```java
public LoginService(
@Transactional
public AuthTokensResult login(LoginCommand command) {
throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
auditUseCase.record(null, AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
User user = userAccountPort.findByEmail(email).orElse(null);
auditUseCase.record(null, AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
auditUseCase.record(user.getId().value(), AuthAuditEventType.LOGIN_FAILED, AuditOutcome.FAILURE, null,
throw new InvalidCredentialsException(GENERIC_AUTH_ERROR);
auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_DISABLED, AuditOutcome.DENIED, null,
throw new AccountDisabledException("Account is disabled");
auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_LOCKED, AuditOutcome.DENIED, null,
throw new AccountLockedException("Account is locked");
refreshTokenRepository.save(refreshToken);
auditUseCase.record(
```



[RefreshTokenService](../../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java)

```java
public RefreshTokenService(
@Transactional(noRollbackFor = {
public AuthTokensResult refresh(RefreshTokenCommand command) {
throw new InvalidRefreshTokenException("Refresh token is invalid");
RefreshToken existingToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
auditUseCase.record(
throw new InvalidRefreshTokenException("Refresh token reuse detected; session revoked");
throw new InvalidRefreshTokenException("Refresh token has been revoked");
refreshTokenRepository.save(existingToken);
throw new RefreshTokenExpiredException("Refresh token has expired");
User user = userAccountPort.findById(existingToken.getUserId())
auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_DISABLED, AuditOutcome.DENIED, null,
throw new AccountDisabledException("Account is disabled");
auditUseCase.record(user.getId().value(), AuthAuditEventType.ACCOUNT_LOCKED, AuditOutcome.DENIED, null,
throw new AccountLockedException("Account is locked");
RefreshToken savedReplacement = refreshTokenRepository.save(replacement);
refreshTokenRepository.save(existingToken);
auditUseCase.record(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — user, audit, common, reliability, security. Key tables touched or relied on — refresh_tokens. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[AuthController](../../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java)

```java
@RequestMapping("/api/v1/auth")
@PostMapping("/register")
@PostMapping("/login")
@PostMapping("/refresh")
@PostMapping("/logout")
@PostMapping("/change-password")
```

## Design review

Email and password become a token pair. What breaks if you collapse the boundary between LoginService and RefreshTokenService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — Two tabs retry the same token. Distinguish a lost response from a stolen token before changing reuse policy. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [AuthPostgresIntegrationTest](../../../src/test/java/com/incidentiq/auth/AuthPostgresIntegrationTest.java), [LoginServiceTest](../../../src/test/java/com/incidentiq/auth/LoginServiceTest.java), [LogoutAndChangePasswordServiceTest](../../../src/test/java/com/incidentiq/auth/LogoutAndChangePasswordServiceTest.java), [RefreshTokenServiceTest](../../../src/test/java/com/incidentiq/auth/RefreshTokenServiceTest.java), [RegisterUserServiceTest](../../../src/test/java/com/incidentiq/auth/RegisterUserServiceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [ChangePasswordCommand](../../../src/main/java/com/incidentiq/auth/application/command/ChangePasswordCommand.java) · application.command.ChangePasswordCommand — record ChangePasswordCommand
- [LoginCommand](../../../src/main/java/com/incidentiq/auth/application/command/LoginCommand.java) · application.command.LoginCommand — record LoginCommand
- [LogoutCommand](../../../src/main/java/com/incidentiq/auth/application/command/LogoutCommand.java) · application.command.LogoutCommand — record LogoutCommand
- [RefreshTokenCommand](../../../src/main/java/com/incidentiq/auth/application/command/RefreshTokenCommand.java) · application.command.RefreshTokenCommand — record RefreshTokenCommand
- [RegisterUserCommand](../../../src/main/java/com/incidentiq/auth/application/command/RegisterUserCommand.java) · application.command.RegisterUserCommand — record RegisterUserCommand
- [ChangePasswordUseCase](../../../src/main/java/com/incidentiq/auth/application/port/in/ChangePasswordUseCase.java) · application.port.in.ChangePasswordUseCase — interface ChangePasswordUseCase
- [LoginUseCase](../../../src/main/java/com/incidentiq/auth/application/port/in/LoginUseCase.java) · application.port.in.LoginUseCase — interface LoginUseCase
- [LogoutUseCase](../../../src/main/java/com/incidentiq/auth/application/port/in/LogoutUseCase.java) · application.port.in.LogoutUseCase — interface LogoutUseCase
- [RefreshTokenUseCase](../../../src/main/java/com/incidentiq/auth/application/port/in/RefreshTokenUseCase.java) · application.port.in.RefreshTokenUseCase — interface RefreshTokenUseCase
- [RegisterUserUseCase](../../../src/main/java/com/incidentiq/auth/application/port/in/RegisterUserUseCase.java) · application.port.in.RegisterUserUseCase — interface RegisterUserUseCase
- [AuthRateLimiterPort](../../../src/main/java/com/incidentiq/auth/application/port/out/AuthRateLimiterPort.java) · application.port.out.AuthRateLimiterPort — interface AuthRateLimiterPort
- [PasswordEncoderPort](../../../src/main/java/com/incidentiq/auth/application/port/out/PasswordEncoderPort.java) · application.port.out.PasswordEncoderPort — interface PasswordEncoderPort
- [RefreshTokenRepositoryPort](../../../src/main/java/com/incidentiq/auth/application/port/out/RefreshTokenRepositoryPort.java) · application.port.out.RefreshTokenRepositoryPort — interface RefreshTokenRepositoryPort
- [TokenProviderPort](../../../src/main/java/com/incidentiq/auth/application/port/out/TokenProviderPort.java) · application.port.out.TokenProviderPort — interface TokenProviderPort
- [AuthTokensResult](../../../src/main/java/com/incidentiq/auth/application/result/AuthTokensResult.java) · application.result.AuthTokensResult — from, toString
- [RegisteredUserResult](../../../src/main/java/com/incidentiq/auth/application/result/RegisteredUserResult.java) · application.result.RegisteredUserResult — from
- [ChangePasswordService](../../../src/main/java/com/incidentiq/auth/application/usecase/ChangePasswordService.java) · application.usecase.ChangePasswordService — changePassword
- [LoginService](../../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java) · application.usecase.LoginService — login
- [LogoutService](../../../src/main/java/com/incidentiq/auth/application/usecase/LogoutService.java) · application.usecase.LogoutService — logout
- [RefreshTokenService](../../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java) · application.usecase.RefreshTokenService — refresh
- [RegisterUserService](../../../src/main/java/com/incidentiq/auth/application/usecase/RegisterUserService.java) · application.usecase.RegisterUserService — register
- [InvalidCredentialsException](../../../src/main/java/com/incidentiq/auth/domain/exception/InvalidCredentialsException.java) · domain.exception.InvalidCredentialsException — class InvalidCredentialsException
- [InvalidPasswordException](../../../src/main/java/com/incidentiq/auth/domain/exception/InvalidPasswordException.java) · domain.exception.InvalidPasswordException — class InvalidPasswordException
- [InvalidRefreshTokenException](../../../src/main/java/com/incidentiq/auth/domain/exception/InvalidRefreshTokenException.java) · domain.exception.InvalidRefreshTokenException — class InvalidRefreshTokenException
- [RefreshTokenExpiredException](../../../src/main/java/com/incidentiq/auth/domain/exception/RefreshTokenExpiredException.java) · domain.exception.RefreshTokenExpiredException — class RefreshTokenExpiredException
- [RefreshToken](../../../src/main/java/com/incidentiq/auth/domain/model/RefreshToken.java) · domain.model.RefreshToken — issueNew, reconstitute, isExpired, isRevoked, isUsed, isActive, markUsed, revoke, getId, getUserId
- [TokenPair](../../../src/main/java/com/incidentiq/auth/domain/model/TokenPair.java) · domain.model.TokenPair — toString
- [RefreshTokenPersistenceAdapter](../../../src/main/java/com/incidentiq/auth/infrastructure/persistence/adapter/RefreshTokenPersistenceAdapter.java) · infrastructure.persistence.adapter.RefreshTokenPersistenceAdapter — save, findByTokenHashForUpdate, findByTokenHash, revokeFamily, revokeAllForUser
- [RefreshTokenEntity](../../../src/main/java/com/incidentiq/auth/infrastructure/persistence/entity/RefreshTokenEntity.java) · infrastructure.persistence.entity.RefreshTokenEntity — getId, getUserId, getTokenHash, getFamilyId, getExpiresAt, getCreatedAt, getUsedAt, setUsedAt, getRevokedAt, setRevokedAt
- [RefreshTokenMapper](../../../src/main/java/com/incidentiq/auth/infrastructure/persistence/mapper/RefreshTokenMapper.java) · infrastructure.persistence.mapper.RefreshTokenMapper — toDomain, toEntity
- [SpringDataRefreshTokenRepository](../../../src/main/java/com/incidentiq/auth/infrastructure/persistence/repository/SpringDataRefreshTokenRepository.java) · infrastructure.persistence.repository.SpringDataRefreshTokenRepository — interface SpringDataRefreshTokenRepository
- [DistributedAuthRateLimiterAdapter](../../../src/main/java/com/incidentiq/auth/infrastructure/security/DistributedAuthRateLimiterAdapter.java) · infrastructure.security.DistributedAuthRateLimiterAdapter — checkRegistrationLimit, checkLoginLimit, recordFailedLogin, resetFailedLogin, checkRefreshLimit
- [InMemoryAuthRateLimiterAdapter](../../../src/main/java/com/incidentiq/auth/infrastructure/security/InMemoryAuthRateLimiterAdapter.java) · infrastructure.security.InMemoryAuthRateLimiterAdapter — checkRegistrationLimit, checkLoginLimit, recordFailedLogin, resetFailedLogin, checkRefreshLimit
- [SpringPasswordEncoderAdapter](../../../src/main/java/com/incidentiq/auth/infrastructure/security/SpringPasswordEncoderAdapter.java) · infrastructure.security.SpringPasswordEncoderAdapter — encode, matches, upgradeEncoding
- [NimbusJwtTokenProviderAdapter](../../../src/main/java/com/incidentiq/auth/infrastructure/token/NimbusJwtTokenProviderAdapter.java) · infrastructure.token.NimbusJwtTokenProviderAdapter — generateAccessToken, getAccessTokenExpirationSeconds, getRefreshTokenExpiration, generateOpaqueRefreshToken, hashRefreshToken
- [AuthController](../../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java) · infrastructure.web.controller.AuthController — register, login, refresh, logout, changePassword
- [ChangePasswordRequest](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/request/ChangePasswordRequest.java) · infrastructure.web.dto.request.ChangePasswordRequest — toString
- [LoginRequest](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/request/LoginRequest.java) · infrastructure.web.dto.request.LoginRequest — toString
- [LogoutRequest](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/request/LogoutRequest.java) · infrastructure.web.dto.request.LogoutRequest — toString
- [RefreshTokenRequest](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/request/RefreshTokenRequest.java) · infrastructure.web.dto.request.RefreshTokenRequest — toString
- [RegisterRequest](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/request/RegisterRequest.java) · infrastructure.web.dto.request.RegisterRequest — toString
- [AuthTokensResponse](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/response/AuthTokensResponse.java) · infrastructure.web.dto.response.AuthTokensResponse — from, toString
- [RegisterResponse](../../../src/main/java/com/incidentiq/auth/infrastructure/web/dto/response/RegisterResponse.java) · infrastructure.web.dto.response.RegisterResponse — from
