package com.incidentiq.dashboard.application.usecase;

import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import com.incidentiq.dashboard.application.port.in.GetDashboardMetricsUseCase;
import com.incidentiq.dashboard.application.port.out.DashboardMetricsPort;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort.AiFeedbackAndCitationCounts;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort.OverviewSnapshot;
import com.incidentiq.dashboard.domain.model.DashboardModels.AiDashboardSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.DashboardOverview;
import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendPoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendsReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumePoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumeReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.ResponseMetricsSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.ServiceHealthSummary;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.KnowledgeStatisticsSummary;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardAggregationService implements GetDashboardMetricsUseCase {

    private final ProjectAccessPort projectAccessPort;
    private final DashboardQueryPort queryPort;
    private final IncidentManagementUseCase incidentUseCase;
    private final ProjectAiManagementUseCase aiManagementUseCase;
    private final ManageKnowledgeUseCase knowledgeUseCase;
    private final DashboardMetricsPort metrics;
    private final Clock clock;
    private DistributedCachePort cachePort;

    public DashboardAggregationService(
            ProjectAccessPort projectAccessPort,
            DashboardQueryPort queryPort,
            IncidentManagementUseCase incidentUseCase,
            ProjectAiManagementUseCase aiManagementUseCase,
            ManageKnowledgeUseCase knowledgeUseCase,
            DashboardMetricsPort metrics,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.queryPort = queryPort;
        this.incidentUseCase = incidentUseCase;
        this.aiManagementUseCase = aiManagementUseCase;
        this.knowledgeUseCase = knowledgeUseCase;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setCachePort(DistributedCachePort cachePort) {
        this.cachePort = cachePort;
    }

    @Override
    public DashboardOverview getOverview(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        if (cachePort != null) {
            String key = CacheKeyBuilder.dashboardOverview(projectId, actingUserId, Map.of("range", range.code()));
            DashboardOverview result = cachePort.getOrLoad(key, Duration.ofSeconds(45), DashboardOverview.class,
                    () -> computeOverview(projectId, actingUserId, range));
            metrics.recordDashboardQuery("overview", Duration.ofNanos(System.nanoTime() - start));
            return result;
        }
        DashboardOverview overview = computeOverview(projectId, actingUserId, range);
        metrics.recordDashboardQuery("overview", Duration.ofNanos(System.nanoTime() - start));
        return overview;
    }

    private DashboardOverview computeOverview(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);

        IncidentStatisticsResult stats = incidentUseCase.getStatistics(projectId, actingUserId, from, to);
        OverviewSnapshot snap = queryPort.fetchOverviewSnapshot(projectId, actingUserId, from, to);
        ProjectUsageSummary aiUsage = aiManagementUseCase.getUsage(projectId, actingUserId, from, to);
        KnowledgeStatisticsSummary kbStats = knowledgeUseCase.getStatistics(projectId, actingUserId);

        double errorRate = snap.totalLogsInPeriod() > 0
                ? Math.round((snap.errorLogsInPeriod() * 10000.0) / snap.totalLogsInPeriod()) / 100.0
                : 0.0;

        return new DashboardOverview(
                projectId,
                range.code(),
                from,
                to,
                stats.activeIncidents(),
                snap.criticalActiveIncidents(),
                snap.highActiveIncidents(),
                stats.resolvedIncidents(),
                snap.activeServices(),
                snap.totalLogsInPeriod(),
                snap.errorLogsInPeriod(),
                errorRate,
                aiUsage.completedJobs(),
                kbStats.indexedDocuments(),
                stats.meanTimeToAcknowledgeSeconds(),
                stats.meanTimeToResolveSeconds(),
                snap.unreadNotifications()
        );
    }

    @Override
    public IncidentTrendsReport getIncidentTrends(
            UUID projectId, UUID actingUserId, DashboardTimeRange range, UUID serviceId, String environment
    ) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);
        List<IncidentTrendPoint> series = queryPort.fetchIncidentTrends(projectId, range, from, to, serviceId, environment);
        metrics.recordDashboardQuery("incident-trends", Duration.ofNanos(System.nanoTime() - start));
        return new IncidentTrendsReport(projectId, range.code(), from, to, series);
    }

    @Override
    public LogVolumeReport getLogVolume(
            UUID projectId, UUID actingUserId, DashboardTimeRange range, UUID serviceId, String environment
    ) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);
        List<LogVolumePoint> series = queryPort.fetchLogVolume(projectId, range, from, to, serviceId, environment);
        metrics.recordDashboardQuery("log-volume", Duration.ofNanos(System.nanoTime() - start));
        return new LogVolumeReport(projectId, range.code(), from, to, series);
    }

    @Override
    public List<ServiceHealthSummary> getServiceSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);
        List<ServiceHealthSummary> items = queryPort.fetchServiceSummaries(projectId, from, to);
        metrics.recordDashboardQuery("service-summary", Duration.ofNanos(System.nanoTime() - start));
        return items;
    }

    @Override
    public ResponseMetricsSummary getResponseMetrics(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);
        IncidentStatisticsResult s = incidentUseCase.getStatistics(projectId, actingUserId, from, to);
        metrics.recordDashboardQuery("response-metrics", Duration.ofNanos(System.nanoTime() - start));
        return new ResponseMetricsSummary(
                projectId,
                range.code(),
                from,
                to,
                s.totalIncidents(),
                s.activeIncidents(),
                s.resolvedIncidents(),
                s.reopenedIncidents(),
                s.unassignedIncidents(),
                s.meanTimeToDetectSeconds(),
                s.meanTimeToAcknowledgeSeconds(),
                s.meanTimeToResolveSeconds(),
                s.meanTimeToMitigateSeconds(),
                s.recurrenceRatePercent(),
                s.incidentsBySeverity(),
                s.incidentsByEnvironment(),
                s.responseTimeDistribution().acknowledgedUnder5m(),
                s.responseTimeDistribution().acknowledged5mTo15m(),
                s.responseTimeDistribution().acknowledgedOver15m(),
                s.responseTimeDistribution().resolvedUnder30m(),
                s.responseTimeDistribution().resolved30mTo2h(),
                s.responseTimeDistribution().resolvedOver2h()
        );
    }

    @Override
    public AiDashboardSummary getAiSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range) {
        long start = System.nanoTime();
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DASHBOARD);
        Instant to = Instant.now(clock);
        Instant from = range.startFrom(to);

        ProjectUsageSummary aiUsage = aiManagementUseCase.getUsage(projectId, actingUserId, from, to);
        KnowledgeStatisticsSummary kbStats = knowledgeUseCase.getStatistics(projectId, actingUserId);
        AiFeedbackAndCitationCounts extra = queryPort.fetchAiFeedbackAndCitationCounts(projectId, from, to);

        metrics.recordDashboardQuery("ai-summary", Duration.ofNanos(System.nanoTime() - start));
        return new AiDashboardSummary(
                projectId,
                range.code(),
                from,
                to,
                aiUsage.totalJobs(),
                aiUsage.completedJobs(),
                aiUsage.failedJobs(),
                aiUsage.totalTokens(),
                aiUsage.totalEstimatedCostUsd(),
                extra.helpfulCount(),
                extra.incorrectCount(),
                kbStats.indexedDocuments(),
                kbStats.staleDocuments(),
                kbStats.totalActiveChunks(),
                extra.retrievalCitationsCount()
        );
    }
}
