# monitoring

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Convert request outcomes into service indicators and budget snapshots. A meter is useful only when scraped with consistent labels.

HttpSloMetricsFilter records request-level outcomes. SloErrorBudgetMetrics.snapshot represents an observed population. Keep event IDs out of metric labels because memory grows with distinct series. Scrapes must be protected separately from public health. Local observations are not another database transaction.

## Walk the boundary



[HttpSloMetricsFilter](../../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java)

```java
public HttpSloMetricsFilter(ObjectProvider<SloErrorBudgetMetrics> sloMetricsProvider) {
protected boolean shouldNotFilter(HttpServletRequest request) {
protected void doFilterInternal(
```



[SloErrorBudgetMetrics](../../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java)

```java
public static final String API_AVAILABILITY_SLO = "api_availability";
public static final String INGESTION_AVAILABILITY_SLO = "ingestion_availability";
public static final String DETECTION_LATENCY_SLO = "detection_latency_sli";
public SloErrorBudgetMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
public void recordOutcome(String sloName, boolean failed) {
tracker.record(failed);
public ErrorBudgetSnapshot snapshot(String sloName) {
throw new IllegalArgumentException("Unknown SLO: " + sloName);
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — reliability. Key tables touched or relied on — no module-owned relational state. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Convert request outcomes into service indicators and budget snapshots. What breaks if you collapse the boundary between HttpSloMetricsFilter and SloErrorBudgetMetrics? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — An instance restarts mid-window. Compare local counters to rates over external samples. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [MonitoringLoggingAndSloTest](../../../src/test/java/com/incidentiq/monitoring/MonitoringLoggingAndSloTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [MonitoringProperties](../../../src/main/java/com/incidentiq/monitoring/config/MonitoringProperties.java) · config.MonitoringProperties — isOtelEnabled, setOtelEnabled, isMetricsAllowUnauthenticated, setMetricsAllowUnauthenticated, getSloWindow, setSloWindow
- [DependencyCapabilitiesHealthIndicator](../../../src/main/java/com/incidentiq/monitoring/health/DependencyCapabilitiesHealthIndicator.java) · health.DependencyCapabilitiesHealthIndicator — health
- [RedisReliabilityHealthIndicator](../../../src/main/java/com/incidentiq/monitoring/health/RedisReliabilityHealthIndicator.java) · health.RedisReliabilityHealthIndicator — health
- [StructuredJsonLogbackEncoder](../../../src/main/java/com/incidentiq/monitoring/logging/StructuredJsonLogbackEncoder.java) · logging.StructuredJsonLogbackEncoder — headerBytes, encode, footerBytes, sanitizeText
- [SloErrorBudgetMetrics](../../../src/main/java/com/incidentiq/monitoring/metrics/SloErrorBudgetMetrics.java) · metrics.SloErrorBudgetMetrics — recordOutcome, snapshot
- [HttpSloMetricsFilter](../../../src/main/java/com/incidentiq/monitoring/web/HttpSloMetricsFilter.java) · web.HttpSloMetricsFilter — shouldNotFilter, doFilterInternal
