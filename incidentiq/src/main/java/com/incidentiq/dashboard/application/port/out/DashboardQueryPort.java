package com.incidentiq.dashboard.application.port.out;

import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendPoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumePoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.ServiceHealthSummary;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DashboardQueryPort {

    OverviewSnapshot fetchOverviewSnapshot(UUID projectId, UUID actingUserId, Instant from, Instant to);

    List<IncidentTrendPoint> fetchIncidentTrends(
            UUID projectId, DashboardTimeRange range, Instant from, Instant to, UUID serviceId, String environment
    );

    List<LogVolumePoint> fetchLogVolume(
            UUID projectId, DashboardTimeRange range, Instant from, Instant to, UUID serviceId, String environment
    );

    List<ServiceHealthSummary> fetchServiceSummaries(UUID projectId, Instant from, Instant to);

    AiFeedbackAndCitationCounts fetchAiFeedbackAndCitationCounts(UUID projectId, Instant from, Instant to);

    record OverviewSnapshot(
            long criticalActiveIncidents,
            long highActiveIncidents,
            long activeServices,
            long totalLogsInPeriod,
            long errorLogsInPeriod,
            long unreadNotifications
    ) {
    }

    record AiFeedbackAndCitationCounts(
            long helpfulCount,
            long incorrectCount,
            long retrievalCitationsCount
    ) {
    }
}
