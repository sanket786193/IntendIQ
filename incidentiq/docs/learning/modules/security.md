# security

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Route matching chooses machine or human authentication. A validated identity enters the security context. Project authorization still belongs downstream.

SecurityConfig chooses between two ordered filter chains. ServiceCredentialVerificationService reads credential, service and project state. The age-limited last-used touch uses a new transaction. Indexed lookup avoids scanning all secrets, but the database and HMAC still have separate costs. Test a disabled project with an otherwise valid key.

## Walk the boundary



[SecurityConfig](../../../src/main/java/com/incidentiq/security/config/SecurityConfig.java)

```java
public SecurityFilterChain ingestionSecurityFilterChain(
public SecurityFilterChain securityFilterChain(
public JwtAuthenticationConverter jwtAuthenticationConverter(JwtRoleConverter roleConverter) {
public PasswordEncoder passwordEncoder(SecurityProperties properties) {
return new DelegatingPasswordEncoder("argon2", encoders);
public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
```



[ServiceApiKeyAuthenticationFilter](../../../src/main/java/com/incidentiq/security/filter/ServiceApiKeyAuthenticationFilter.java)

```java
public static final String API_KEY_HEADER = "X-IncidentIQ-API-Key";
public ServiceApiKeyAuthenticationFilter(
protected void doFilterInternal(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — reliability, service, common, audit. Key tables touched or relied on — service_credentials. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Route matching chooses machine or human authentication. What breaks if you collapse the boundary between SecurityConfig and ServiceApiKeyAuthenticationFilter? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A browser token is sent to ingestion. Assert rejection under the first chain even for admins. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [InMemoryAuthRateLimiterTest](../../../src/test/java/com/incidentiq/security/InMemoryAuthRateLimiterTest.java), [JwtTokenAndAuthorizationTest](../../../src/test/java/com/incidentiq/security/JwtTokenAndAuthorizationTest.java), [ProductionConfigurationValidatorTest](../../../src/test/java/com/incidentiq/security/ProductionConfigurationValidatorTest.java), [WebSecuritySliceTest](../../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [JwtRoleConverter](../../../src/main/java/com/incidentiq/security/authorization/JwtRoleConverter.java) · authorization.JwtRoleConverter — convert
- [JwtConfig](../../../src/main/java/com/incidentiq/security/config/JwtConfig.java) · config.JwtConfig — jwtRsaKeyPair, jwtEncoder, jwtDecoder, validate
- [ProductionConfigurationValidator](../../../src/main/java/com/incidentiq/security/config/ProductionConfigurationValidator.java) · config.ProductionConfigurationValidator — afterPropertiesSet
- [SecurityConfig](../../../src/main/java/com/incidentiq/security/config/SecurityConfig.java) · config.SecurityConfig — ingestionSecurityFilterChain, securityFilterChain, jwtAuthenticationConverter, passwordEncoder, corsConfigurationSource
- [SecurityProperties](../../../src/main/java/com/incidentiq/security/config/SecurityProperties.java) · config.SecurityProperties — getJwt, getPassword, getRateLimit, getCors, getIssuer, setIssuer, getAudience, setAudience, getAccessTokenExpiration, setAccessTokenExpiration
- [ServiceApiKeyAuthenticationFilter](../../../src/main/java/com/incidentiq/security/filter/ServiceApiKeyAuthenticationFilter.java) · filter.ServiceApiKeyAuthenticationFilter — doFilterInternal
- [CustomAccessDeniedHandler](../../../src/main/java/com/incidentiq/security/handler/CustomAccessDeniedHandler.java) · handler.CustomAccessDeniedHandler — handle
- [CustomAuthenticationEntryPoint](../../../src/main/java/com/incidentiq/security/handler/CustomAuthenticationEntryPoint.java) · handler.CustomAuthenticationEntryPoint — commence
- [ServicePrincipal](../../../src/main/java/com/incidentiq/security/principal/ServicePrincipal.java) · principal.ServicePrincipal — toString
- [InMemoryAuthRateLimiter](../../../src/main/java/com/incidentiq/security/ratelimit/InMemoryAuthRateLimiter.java) · ratelimit.InMemoryAuthRateLimiter — checkRegistration, checkLogin, recordFailedLogin, resetFailedLogin, checkRefresh
- [ServiceCredentialAttemptLimiter](../../../src/main/java/com/incidentiq/security/ratelimit/ServiceCredentialAttemptLimiter.java) · ratelimit.ServiceCredentialAttemptLimiter — checkAllowed, recordFailure, reset
