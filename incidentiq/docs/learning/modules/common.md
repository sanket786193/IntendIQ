# common

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Turn failures into a shared HTTP error representation. This keeps API clients independent of exception classes.

GlobalExceptionHandler translates controller errors. ProblemDetailFactory builds the client representation. MVC advice is downstream of security filters, so verify the separate security handlers. Error serialization is proportional to the returned bytes. Cap client-visible details and correlate with restricted logs.

## Walk the boundary



[GlobalExceptionHandler](../../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java)

```java
public ResponseEntity<ProblemDetail> handleRateLimit(
public ResponseEntity<ProblemDetail> handleDomainException(
public ResponseEntity<ProblemDetail> handleValidation(
public ResponseEntity<ProblemDetail> handleMethodValidation(
public ResponseEntity<ProblemDetail> handleUnreadableBody(
public ResponseEntity<ProblemDetail> handleAuthenticationException(
public ResponseEntity<ProblemDetail> handleAccessDenied(
public ResponseEntity<ProblemDetail> handleOptimisticLock(
public ResponseEntity<ProblemDetail> handleUnexpected(
```



[ProblemDetailFactory](../../../src/main/java/com/incidentiq/common/response/ProblemDetailFactory.java)

```java
public final class ProblemDetailFactory {
public static final String CORRELATION_ID_MDC_KEY = "correlationId";
public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
public static ProblemDetail create(HttpStatus status, String detail, String instancePath) {
String correlationId = MDC.get(CORRELATION_ID_MDC_KEY);
public static ProblemDetail create(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — none outside this package. Key tables touched or relied on — no module-owned relational state. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Turn failures into a shared HTTP error representation. What breaks if you collapse the boundary between GlobalExceptionHandler and ProblemDetailFactory? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A lower layer includes sensitive details. Assert the serialized body and status with a web slice. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [PasswordPolicyValidatorTest](../../../src/test/java/com/incidentiq/common/PasswordPolicyValidatorTest.java), [WebSecuritySliceTest](../../../src/test/java/com/incidentiq/security/WebSecuritySliceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [OpenApiConfig](../../../src/main/java/com/incidentiq/common/config/OpenApiConfig.java) · config.OpenApiConfig — incidentIqOpenApi
- [ConcurrentResourceModificationException](../../../src/main/java/com/incidentiq/common/exception/ConcurrentResourceModificationException.java) · exception.ConcurrentResourceModificationException — class ConcurrentResourceModificationException
- [ErrorCode](../../../src/main/java/com/incidentiq/common/exception/ErrorCode.java) · exception.ErrorCode — enum ErrorCode
- [IncidentIqException](../../../src/main/java/com/incidentiq/common/exception/IncidentIqException.java) · exception.IncidentIqException — getErrorCode
- [RateLimitExceededException](../../../src/main/java/com/incidentiq/common/exception/RateLimitExceededException.java) · exception.RateLimitExceededException — getRetryAfterSeconds
- [ResourceNotFoundException](../../../src/main/java/com/incidentiq/common/exception/ResourceNotFoundException.java) · exception.ResourceNotFoundException — class ResourceNotFoundException
- [GlobalExceptionHandler](../../../src/main/java/com/incidentiq/common/response/GlobalExceptionHandler.java) · response.GlobalExceptionHandler — handleRateLimit, handleDomainException, handleValidation, handleMethodValidation, handleUnreadableBody, handleAuthenticationException, handleAccessDenied, handleOptimisticLock, handleUnexpected
- [PagedResponse](../../../src/main/java/com/incidentiq/common/response/PagedResponse.java) · response.PagedResponse — from
- [ProblemDetailFactory](../../../src/main/java/com/incidentiq/common/response/ProblemDetailFactory.java) · response.ProblemDetailFactory — create
- [PasswordPolicyValidator](../../../src/main/java/com/incidentiq/common/validation/PasswordPolicyValidator.java) · validation.PasswordPolicyValidator — validate
