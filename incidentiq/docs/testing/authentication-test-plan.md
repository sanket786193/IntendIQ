# Authentication Test Plan & Local Execution Guide (Phase 02)

## 1. Test Layers

| Test Suite | Scope & Infrastructure | Key Scenarios Covered |
|---|---|---|
| **Unit Tests** (`UserDomainTest`, `PasswordPolicyValidatorTest`, `RegisterUserServiceTest`, `LoginServiceTest`, `RefreshTokenServiceTest`, `LogoutAndChangePasswordServiceTest`, `JwtTokenAndAuthorizationTest`, `InMemoryAuthRateLimiterTest`) | Pure JUnit 5 + Mockito at port boundaries + deterministic `Clock` | Email normalization, NIST password policy, default `USER` role, disabled/locked user blocking, generic login errors, rotation & reuse revocation, logout cross-user guard, password change revocation, JWT claim/signature validation, bounded rate limiting |
| **Security WebMvc Slice** (`WebSecuritySliceTest`) | `@WebMvcTest` + real `SecurityConfig` & `JwtConfig` (no Docker needed) | Privilege escalation payload ignored, `Cache-Control: no-store`, `401`/`403`/`429` RFC 9457 `ProblemDetail`, expired/wrong-issuer/wrong-audience JWT rejection, RBAC (`USER` vs `ADMIN`), default-deny |
| **PostgreSQL Integration** (`AuthPostgresIntegrationTest`, `UserPersistenceIntegrationTest`) | `@SpringBootTest` / `@DataJpaTest` + Testcontainers `postgres:16-alpine` + Flyway | `V1`/`V2` migrations, DB unique email constraint, hashed refresh tokens, rotation & committed replay revocation, **concurrent refresh race test**, password change revocation, audit log persistence, SQL injection input safety |
| **Architecture Tests** (`ArchitectureFitnessTest`) | ArchUnit | Domain free of Spring/JPA/Servlet, application free of infrastructure, controllers free of persistence, cross-module boundary isolation, zero cyclic module dependencies |

---

## 2. Local Environment & Run Commands

1. Generate local RSA keys (never commit `certs/`):
   ```bash
   mkdir -p certs
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out certs/jwt-private.pem
   openssl rsa -pubout -in certs/jwt-private.pem -out certs/jwt-public.pem
   ```
2. Copy `.env.example` to `.env`, set local PostgreSQL password, and start PostgreSQL:
   ```bash
   docker compose up -d
   ```
3. Run unit, slice, and ArchUnit tests (no Docker required):
   ```bash
   ./mvnw test -Dtest='!*IntegrationTest,!*ApplicationTests'
   ```
4. Run the full verification suite including PostgreSQL Testcontainers integration tests (requires running Docker daemon):
   ```bash
   ./mvnw verify
   ```
