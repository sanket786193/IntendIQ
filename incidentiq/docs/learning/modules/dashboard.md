# dashboard

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Authorized users request a time range. Scoped SQL returns overview and trend views. The UI can refetch after a stream interruption.

DashboardAggregationService runs read-only and requires VIEW_DASHBOARD. JdbcDashboardQueryAdapter.fetchOverviewSnapshot receives project, user and time bounds. Grouping n source rows into b buckets can require O(n) scans and O(b) result space. Test two users with different inbox state and identical project filters.

## Walk the boundary



[DashboardAggregationService](../../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java)

```java
@Transactional(readOnly = true)
public DashboardAggregationService(
public void setCachePort(DistributedCachePort cachePort) {
public DashboardOverview getOverview(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
return new DashboardOverview(
public IncidentTrendsReport getIncidentTrends(
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
return new IncidentTrendsReport(projectId, range.code(), from, to, series);
public LogVolumeReport getLogVolume(
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
return new LogVolumeReport(projectId, range.code(), from, to, series);
public List<ServiceHealthSummary> getServiceSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
public ResponseMetricsSummary getResponseMetrics(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
return new ResponseMetricsSummary(
public AiDashboardSummary getAiSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
return new AiDashboardSummary(
```



[JdbcDashboardQueryAdapter](../../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java)

```java
public JdbcDashboardQueryAdapter(NamedParameterJdbcTemplate jdbc) {
public OverviewSnapshot fetchOverviewSnapshot(UUID projectId, UUID actingUserId, Instant from, Instant to) {
return new OverviewSnapshot(
public List<IncidentTrendPoint> fetchIncidentTrends(
public List<LogVolumePoint> fetchLogVolume(
public List<ServiceHealthSummary> fetchServiceSummaries(UUID projectId, Instant from, Instant to) {
return new ServiceHealthSummary(
public AiFeedbackAndCitationCounts fetchAiFeedbackAndCitationCounts(UUID projectId, Instant from, Instant to) {
return new AiFeedbackAndCitationCounts(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — analysis, incident, project, rag, reliability. Key tables touched or relied on — incidents, log_events. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[DashboardController](../../../src/main/java/com/incidentiq/dashboard/infrastructure/web/controller/DashboardController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/dashboard")
@GetMapping("/overview")
@GetMapping("/incident-trends")
@GetMapping("/log-volume")
@GetMapping("/service-summary")
@GetMapping("/response-metrics")
@GetMapping("/ai-summary")
```

## Design review

Authorized users request a time range. What breaks if you collapse the boundary between DashboardAggregationService and JdbcDashboardQueryAdapter? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A trend differs from a list during concurrent updates. Compare range endpoints and snapshot boundaries. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [DashboardAggregationServiceTest](../../../src/test/java/com/incidentiq/dashboard/DashboardAggregationServiceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [GetDashboardMetricsUseCase](../../../src/main/java/com/incidentiq/dashboard/application/port/in/GetDashboardMetricsUseCase.java) · application.port.in.GetDashboardMetricsUseCase — interface GetDashboardMetricsUseCase
- [DashboardMetricsPort](../../../src/main/java/com/incidentiq/dashboard/application/port/out/DashboardMetricsPort.java) · application.port.out.DashboardMetricsPort — interface DashboardMetricsPort
- [DashboardQueryPort](../../../src/main/java/com/incidentiq/dashboard/application/port/out/DashboardQueryPort.java) · application.port.out.DashboardQueryPort — interface DashboardQueryPort
- [DashboardAggregationService](../../../src/main/java/com/incidentiq/dashboard/application/usecase/DashboardAggregationService.java) · application.usecase.DashboardAggregationService — setCachePort, getOverview, getIncidentTrends, getLogVolume, getServiceSummary, getResponseMetrics, getAiSummary
- [DashboardModels](../../../src/main/java/com/incidentiq/dashboard/domain/model/DashboardModels.java) · domain.model.DashboardModels — DashboardOverview, IncidentTrendPoint, LogVolumePoint, ServiceHealthSummary, ResponseMetricsSummary, AiDashboardSummary, LogVolumeReport, IncidentTrendsReport
- [DashboardTimeRange](../../../src/main/java/com/incidentiq/dashboard/domain/model/DashboardTimeRange.java) · domain.model.DashboardTimeRange — code, duration, pgInterval, startFrom, fromString
- [MicrometerDashboardMetricsAdapter](../../../src/main/java/com/incidentiq/dashboard/infrastructure/metrics/MicrometerDashboardMetricsAdapter.java) · infrastructure.metrics.MicrometerDashboardMetricsAdapter — recordDashboardQuery
- [JdbcDashboardQueryAdapter](../../../src/main/java/com/incidentiq/dashboard/infrastructure/persistence/JdbcDashboardQueryAdapter.java) · infrastructure.persistence.JdbcDashboardQueryAdapter — fetchOverviewSnapshot, fetchIncidentTrends, fetchLogVolume, fetchServiceSummaries, fetchAiFeedbackAndCitationCounts
- [DashboardController](../../../src/main/java/com/incidentiq/dashboard/infrastructure/web/controller/DashboardController.java) · infrastructure.web.controller.DashboardController — overview, incidentTrends, logVolume, serviceSummary, responseMetrics, aiSummary
