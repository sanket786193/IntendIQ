# config

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Provide request correlation and an injectable time source. Correlation ties logs together. A clock makes expiry boundaries reproducible.

CorrelationIdFilter.doFilterInternal sets and removes MDC data around downstream work. ClockConfig.utcClock provides time through dependency injection. Neither owns a database transaction. Processing scales with accepted header length. Test malformed IDs and thread reuse, and treat external IDs as untrusted context.

## Walk the boundary



[CorrelationIdFilter](../../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java)

```java
protected void doFilterInternal(
MDC.put(ProblemDetailFactory.CORRELATION_ID_MDC_KEY, correlationId);
MDC.remove(ProblemDetailFactory.CORRELATION_ID_MDC_KEY);
```



[ClockConfig](../../../src/main/java/com/incidentiq/config/ClockConfig.java)

```java
public Clock utcClock() {
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common. Key tables touched or relied on — no module-owned relational state. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Provide request correlation and an injectable time source. What breaks if you collapse the boundary between CorrelationIdFilter and ClockConfig? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A pooled thread serves a second request. Test context cleanup on an exceptional return. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [MonitoringLoggingAndSloTest](../../../src/test/java/com/incidentiq/monitoring/MonitoringLoggingAndSloTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [ClockConfig](../../../src/main/java/com/incidentiq/config/ClockConfig.java) · ClockConfig — utcClock
- [CorrelationIdFilter](../../../src/main/java/com/incidentiq/config/CorrelationIdFilter.java) · CorrelationIdFilter — doFilterInternal
