package com.incidentiq.dashboard.application.port.in;

import com.incidentiq.dashboard.domain.model.DashboardModels.AiDashboardSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.DashboardOverview;
import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendsReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumeReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.ResponseMetricsSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.ServiceHealthSummary;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import java.util.List;
import java.util.UUID;

public interface GetDashboardMetricsUseCase {

    DashboardOverview getOverview(UUID projectId, UUID actingUserId, DashboardTimeRange range);

    IncidentTrendsReport getIncidentTrends(
            UUID projectId, UUID actingUserId, DashboardTimeRange range, UUID serviceId, String environment
    );

    LogVolumeReport getLogVolume(
            UUID projectId, UUID actingUserId, DashboardTimeRange range, UUID serviceId, String environment
    );

    List<ServiceHealthSummary> getServiceSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range);

    ResponseMetricsSummary getResponseMetrics(UUID projectId, UUID actingUserId, DashboardTimeRange range);

    AiDashboardSummary getAiSummary(UUID projectId, UUID actingUserId, DashboardTimeRange range);
}
