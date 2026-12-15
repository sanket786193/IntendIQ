# 07 security mastery

[Contents](README.md) · [08 postgresql mastery](08-postgresql-mastery.md) →

## Four entry paths

- Register via [AuthController](../../src/main/java/com/incidentiq/auth/infrastructure/web/controller/AuthController.java) and RegisterUserService. Normalize email, validate credentials, hash, construct User, register through the account port. Database constraints remain the final concurrency check.
- Login checks credentials and disabled or locked status. [NimbusJwtTokenProviderAdapter](../../src/main/java/com/incidentiq/auth/infrastructure/token/NimbusJwtTokenProviderAdapter.java) issues tokens. A JWT contains encoded header, payload and signature. Verify with the public key. A signed access token can remain valid after database changes until the enforced checks reject it.
- Refresh hashes the submitted opaque token, locks its row, checks used, revoked and expired states and account status, consumes it and issues a successor. Reuse revokes the family. Two clients racing can invalidate a newly issued successor. A revoked refresh family alone does not erase signed access tokens.
- Machine authentication parses X-IncidentIQ-API-Key. The public prefix locates a credential. Secret verification, expiry, revocation, service status and project status precede deriving scope. A last-used update has independent propagation.



[SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java)

```java
.securityMatcher("/api/v1/logs/ingest/**")
.csrf(AbstractHttpConfigurer::disable)
.anyRequest().hasRole("INGESTION_SERVICE")
CorsConfigurationSource corsConfigurationSource,
.csrf(AbstractHttpConfigurer::disable)
.cors(cors -> cors.configurationSource(corsConfigurationSource))
auth.requestMatchers(HttpMethod.POST,
.requestMatchers(HttpMethod.GET,
auth.requestMatchers(HttpMethod.GET,
auth.requestMatchers(HttpMethod.GET, "/actuator/prometheus", "/actuator/metrics", "/actuator/metrics/**")
auth.requestMatchers(HttpMethod.GET, "/actuator/prometheus", "/actuator/metrics", "/actuator/metrics/**")
.hasRole("ADMIN");
auth.requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
.requestMatchers("/api/v1/users/me/notification-preferences/**").authenticated()
.requestMatchers("/api/v1/notifications/**").authenticated()
.requestMatchers(HttpMethod.POST, "/api/v1/auth/change-password").authenticated()
.requestMatchers("/api/v1/projects/**").authenticated()
.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(
public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
configuration.setAllowedOrigins(properties.getCors().getAllowedOrigins());
configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id", "Last-Event-ID", "Idempotency-Key"));
```



[RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java)

```java
@Transactional(noRollbackFor = {
RefreshToken existingToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
refreshTokenRepository.save(existingToken);
refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
refreshTokenRepository.revokeFamily(existingToken.getFamilyId(), now);
RefreshToken savedReplacement = refreshTokenRepository.save(replacement);
existingToken.markUsed(savedReplacement.getId(), now);
refreshTokenRepository.save(existingToken);
```

Authentication establishes identity. Authorization checks global roles converted by [JwtRoleConverter](../../src/main/java/com/incidentiq/security/authorization/JwtRoleConverter.java) and project membership via requireAccess. Missing credentials normally lead to 401 and insufficient rights to 403, with resource hiding dependent on exception mapping. CSRF is disabled in the stateless chains. Explicit bearer headers avoid automatic cookie attachment. Revisit this if switching to cookie auth. CORS controls browser cross-origin access and cannot secure a server-to-server request. XSS can read sessionStorage, so avoid unsafe HTML and protect scripts. Webhook SSRF checks and request rate limiting defend separate boundaries.

### Where does plaintext become a verifier?

[RegisterUserService](../../src/main/java/com/incidentiq/auth/application/usecase/RegisterUserService.java) · Registration encodes the password before User.register. The adapter isolates the password algorithm and stored format.

**Try it** — Why not reversible encryption? Write a counterexample before reading the answer key.

### Why verify a dummy hash?

[LoginService](../../src/main/java/com/incidentiq/auth/application/usecase/LoginService.java) · Unknown accounts still incur password work. This reduces an obvious timing difference alongside generic invalid credentials.

**Try it** — Does this guarantee constant endpoint timing? Write a counterexample before reading the answer key.

### What makes a bearer token trustworthy?

[JwtConfig](../../src/main/java/com/incidentiq/security/config/JwtConfig.java) · RSA verification binds the encoded header and claims to the signature. The decoder also checks intended audience and issuer requirements.

**Try it** — Can a client read the payload? Write a counterexample before reading the answer key.

### Why lock the refresh row?

[RefreshTokenService](../../src/main/java/com/incidentiq/auth/application/usecase/RefreshTokenService.java) · Rotation consumes a single-use credential under a database lock. A second exchange can see the used state and revoke the family.

**Try it** — Why noRollbackFor on selected errors? Write a counterexample before reading the answer key.

### Why share refreshPromise?

[apiClient.ts](../../frontend/src/lib/apiClient.ts) · Concurrent 401s in one JS runtime can share one exchange. This reduces accidental family reuse during parallel requests.

**Try it** — What happens across tabs? Write a counterexample before reading the answer key.

### How are machines separated from humans?

[SecurityConfig](../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) · The ordered ingestion chain requires INGESTION_SERVICE. Management endpoints use bearer authentication and global roles.

**Try it** — Does a valid bearer JWT grant ingestion? Write a counterexample before reading the answer key.

### How do you prevent IDOR?

[ProjectAuthorizationService](../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java) · Look up membership for the specific project and actor. Check ProjectPermission against the member role before scoped reads.

**Try it** — What if the incident belongs to another project? Write a counterexample before reading the answer key.

### Why split the service key?

[SecureServiceCredentialCryptoAdapter](../../src/main/java/com/incidentiq/service/infrastructure/credential/SecureServiceCredentialCryptoAdapter.java) · The identifier selects a row and the random secret proves possession. Production HMAC uses a separate secret and MessageDigest.isEqual compares verifiers.

**Try it** — How does HMAC key rotation affect stored hashes? Write a counterexample before reading the answer key.

### How does rotation avoid two successors?

[ServiceCredentialService](../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java) · A pessimistic lookup serializes competing rotations. The old credential is revoked inside the change transaction.

**Try it** — Will an old producer keep working? Write a counterexample before reading the answer key.

### Why validate outbound hosts?

[WebhookUrlValidator](../../src/main/java/com/incidentiq/notification/domain/service/WebhookUrlValidator.java) · Server-side callbacks could otherwise target internal services. The validator checks scheme, user info and restricted addresses with configurable DNS checks.

**Try it** — Is URL validation sufficient? Write a counterexample before reading the answer key.
