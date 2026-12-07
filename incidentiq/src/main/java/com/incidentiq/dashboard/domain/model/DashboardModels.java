package com.incidentiq.dashboard.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DashboardModels {

    private DashboardModels() {
    }

    public record DashboardOverview(
            UUID projectId,
            String range,
            Instant periodStart,
            Instant periodEnd,
            long activeIncidents,
            long criticalIncidents,
            long highIncidents,
            long resolvedInPeriod,
            long activeServices,
            long totalLogsInPeriod,
            long errorLogsInPeriod,
            double errorRatePercent,
            long aiAnalysesCompleted,
            long knowledgeDocumentsIndexed,
            Double meanTimeToAcknowledgeSeconds,
            Double meanTimeToResolveSeconds,
            long recentUnreadNotifications
    ) {
    }

    public record IncidentTrendPoint(
            Instant bucketStart,
            long totalCreated,
            long criticalCount,
            long highCount,
            long resolvedCount
    ) {
    }

    public record LogVolumePoint(
            Instant bucketStart,
            long totalLogs,
            long errorLogs,
            long warnLogs,
            long fatalLogs
    ) {
    }

    public record ServiceHealthSummary(
            UUID serviceId,
            String serviceName,
            String environment,
            String status,
            long activeIncidents,
            long totalLogsInPeriod,
            long errorLogsInPeriod,
            double errorRatePercent
    ) {
    }

    public record ResponseMetricsSummary(
            UUID projectId,
            String range,
            Instant periodStart,
            Instant periodEnd,
            long totalIncidents,
            long activeIncidents,
            long resolvedIncidents,
            long reopenedIncidents,
            long unassignedIncidents,
            Double mttdSeconds,
            Double mttaSeconds,
            Double mttrSeconds,
            Double mttmSeconds,
            Double recurrenceRatePercent,
            Map<String, Long> incidentsBySeverity,
            Map<String, Long> incidentsByEnvironment,
            long acknowledgedUnder5m,
            long acknowledged5mTo15m,
            long acknowledgedOver15m,
            long resolvedUnder30m,
            long resolved30mTo2h,
            long resolvedOver2h
    ) {
    }

    public record AiDashboardSummary(
            UUID projectId,
            String range,
            Instant periodStart,
            Instant periodEnd,
            long totalJobs,
            long completedJobs,
            long failedJobs,
            long totalTokens,
            BigDecimal estimatedCostUsd,
            long helpfulFeedbackCount,
            long incorrectFeedbackCount,
            long knowledgeDocumentsIndexed,
            long knowledgeDocumentsStale,
            long knowledgeChunksTotal,
            long retrievalCitationsCount
    ) {
    }

    public record LogVolumeReport(
            UUID projectId,
            String range,
            Instant periodStart,
            Instant periodEnd,
            List<LogVolumePoint> series
    ) {
    }

    public record IncidentTrendsReport(
            UUID projectId,
            String range,
            Instant periodStart,
            Instant periodEnd,
            List<IncidentTrendPoint> series
    ) {
    }
}
