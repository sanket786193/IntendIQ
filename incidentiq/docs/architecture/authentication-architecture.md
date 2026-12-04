# Authentication Architecture (Phase 02)

## 1. Hexagonal Request Flow

```mermaid
flowchart TD
    Client["HTTP Client"] -->|"HTTPS / JSON + Bearer JWT"| Filter["CorrelationIdFilter & SecurityFilterChain"]
    Filter -->|"OAuth2 Resource Server (NimbusJwtDecoder)"| AuthZ["RBAC & Method Security (@PreAuthorize)"]
    AuthZ -->|"Valid Request"| Controller["REST Controller (AuthController / UserProfileController / AdminUserController)"]
    Controller -->|"Command / Query"| PortIn["Application Input Port (*UseCase)"]
    PortIn --> UseCase["Application Use Case Service"]
    UseCase --> Domain["Domain Aggregates & Value Objects (User, Email, RefreshToken)"]
    UseCase -->|"Outbound Port"| PortOut["Output Ports (UserRepositoryPort, RefreshTokenRepositoryPort, TokenProviderPort, PasswordEncoderPort, AuthRateLimiterPort)"]
    UseCase -->|"Cross-Module Port"| AuditPort["RecordAuthAuditUseCase (audit)"]
    PortOut --> Adapter["Infrastructure Adapters (JPA, NimbusJwtEncoder, Argon2id, InMemoryAuthRateLimiter)"]
    Adapter --> Postgres["PostgreSQL (Flyway V1 & V2)"]
```

---

## 2. Registration Sequence

```mermaid
sequenceDiagram
    actor User as Client
    participant Ctrl as AuthController
    participant UC as RegisterUserService
    participant RL as AuthRateLimiterPort
    participant Enc as PasswordEncoderPort (Argon2id)
    participant UserPort as UserAccountManagementPort
    participant Audit as RecordAuthAuditUseCase

    User->>Ctrl: POST /api/v1/auth/register
    Ctrl->>UC: register(RegisterUserCommand)
    UC->>UC: Email.of(email) [normalize & validate]
    UC->>RL: checkRegistrationLimit(ip, email)
    UC->>UC: PasswordPolicyValidator.validate(...)
    UC->>UserPort: existsByEmail(email)
    alt Email available
        UC->>Enc: encode(password)
        UC->>UC: User.register(..., Role.USER only)
        UC->>UserPort: registerNewUser(user)
        UC->>Audit: record(USER_REGISTERED, SUCCESS)
        UC-->>Ctrl: RegisteredUserResult (201 Created)
    else Duplicate email (or DB unique constraint)
        UC-->>Ctrl: DuplicateEmailException (409 Conflict)
    end
```

---

## 3. Login Sequence

```mermaid
sequenceDiagram
    actor User as Client
    participant Ctrl as AuthController
    participant UC as LoginService
    participant RL as AuthRateLimiterPort
    participant UserPort as UserAccountManagementPort
    participant Enc as PasswordEncoderPort
    participant Tok as TokenProviderPort
    participant Repo as RefreshTokenRepositoryPort
    participant Audit as RecordAuthAuditUseCase

    User->>Ctrl: POST /api/v1/auth/login
    Ctrl->>UC: login(LoginCommand)
    UC->>RL: checkLoginLimit(ip, email)
    UC->>UserPort: findByEmail(email)
    UC->>Enc: matches(password, hashOrDummy)
    alt Valid password & ACTIVE account
        UC->>RL: resetFailedLogin(ip, email)
        UC->>UserPort: updateUser(lastLoginAt)
        UC->>Tok: generateAccessToken(user) [RS256 JWT]
        UC->>Tok: generateOpaqueRefreshToken() + hashRefreshToken()
        UC->>Repo: save(RefreshToken with familyId)
        UC->>Audit: record(LOGIN_SUCCEEDED, SUCCESS)
        UC-->>Ctrl: 200 OK (Cache-Control: no-store)
    else Invalid credentials / DISABLED / LOCKED
        UC->>RL: recordFailedLogin(ip, email)
        UC->>Audit: record(LOGIN_FAILED / ACCOUNT_*, FAILURE/DENIED)
        UC-->>Ctrl: 401 Unauthorized / 403 Forbidden
    end
```

---

## 4. Refresh Token Rotation & Reuse Detection

```mermaid
sequenceDiagram
    actor Client
    participant Ctrl as AuthController
    participant UC as RefreshTokenService
    participant Repo as RefreshTokenRepositoryPort
    participant Tok as TokenProviderPort
    participant Audit as RecordAuthAuditUseCase

    Client->>Ctrl: POST /api/v1/auth/refresh
    Ctrl->>UC: refresh(RefreshTokenCommand)
    UC->>Repo: findByTokenHashForUpdate(sha256(token)) [SELECT FOR UPDATE]
    alt Token already used (replay / race)
        UC->>Repo: revokeFamily(familyId, now) [committed via noRollbackFor]
        UC->>Audit: record(REFRESH_TOKEN_REUSE_DETECTED, FAILURE)
        UC-->>Ctrl: 401 Unauthorized
    else Token active & user ACTIVE
        UC->>Tok: generateOpaqueRefreshToken()
        UC->>Repo: save(newToken in same familyId & original expiresAt)
        UC->>Repo: save(existingToken marked usedAt + replacedByTokenId)
        UC->>Tok: generateAccessToken(user)
        UC->>Audit: record(TOKEN_REFRESHED, SUCCESS)
        UC-->>Ctrl: 200 OK (new access + refresh tokens)
    end
```

---

## 5. Logout Sequence

```mermaid
sequenceDiagram
    actor Client
    participant Ctrl as AuthController
    participant UC as LogoutService
    participant Repo as RefreshTokenRepositoryPort
    participant Audit as RecordAuthAuditUseCase

    Client->>Ctrl: POST /api/v1/auth/logout (optional JWT + optional refreshToken)
    Ctrl->>UC: logout(LogoutCommand)
    alt Refresh token supplied
        UC->>Repo: findByTokenHash(sha256(token))
        alt Caller authenticated & token belongs to another user
            UC->>Audit: record(ACCESS_DENIED, DENIED)
            UC-->>Ctrl: 403 Forbidden
        else Token belongs to caller or unauthenticated valid token
            UC->>Repo: revokeFamily(familyId, now)
            UC->>Audit: record(LOGOUT_SUCCEEDED, SUCCESS)
            UC-->>Ctrl: 204 No Content
        end
    else Authenticated caller without refresh token
        UC->>Repo: revokeAllForUser(userId, now)
        UC->>Audit: record(LOGOUT_SUCCEEDED, SUCCESS)
        UC-->>Ctrl: 204 No Content
    end
```
