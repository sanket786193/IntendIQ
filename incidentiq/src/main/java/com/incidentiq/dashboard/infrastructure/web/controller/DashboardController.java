package com.incidentiq.dashboard.infrastructure.web.controller;

import com.incidentiq.dashboard.application.port.in.GetDashboardMetricsUseCase;
import com.incidentiq.dashboard.domain.model.DashboardModels.AiDashboardSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.DashboardOverview;
import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendsReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumeReport;
import com.incidentiq.dashboard.domain.model.DashboardModels.ResponseMetricsSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.ServiceHealthSummary;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/dashboard")
public class DashboardController {

    private final GetDashboardMetricsUseCase dashboardUseCase;

    public DashboardController(GetDashboardMetricsUseCase dashboardUseCase) {
        this.dashboardUseCase = dashboardUseCase;
    }

    @GetMapping("/overview")
    public ResponseEntity<DashboardOverview> overview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "24H") String range
    ) {
        return ResponseEntity.ok(dashboardUseCase.getOverview(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range)
        ));
    }

    @GetMapping("/incident-trends")
    public ResponseEntity<IncidentTrendsReport> incidentTrends(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "7D") String range,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String environment
    ) {
        return ResponseEntity.ok(dashboardUseCase.getIncidentTrends(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range), serviceId, environment
        ));
    }

    @GetMapping("/log-volume")
    public ResponseEntity<LogVolumeReport> logVolume(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "24H") String range,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String environment
    ) {
        return ResponseEntity.ok(dashboardUseCase.getLogVolume(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range), serviceId, environment
        ));
    }

    @GetMapping("/service-summary")
    public ResponseEntity<List<ServiceHealthSummary>> serviceSummary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "24H") String range
    ) {
        return ResponseEntity.ok(dashboardUseCase.getServiceSummary(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range)
        ));
    }

    @GetMapping("/response-metrics")
    public ResponseEntity<ResponseMetricsSummary> responseMetrics(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "30D") String range
    ) {
        return ResponseEntity.ok(dashboardUseCase.getResponseMetrics(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range)
        ));
    }

    @GetMapping("/ai-summary")
    public ResponseEntity<AiDashboardSummary> aiSummary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "30D") String range
    ) {
        return ResponseEntity.ok(dashboardUseCase.getAiSummary(
                projectId, UUID.fromString(jwt.getSubject()), DashboardTimeRange.fromString(range)
        ));
    }
}
