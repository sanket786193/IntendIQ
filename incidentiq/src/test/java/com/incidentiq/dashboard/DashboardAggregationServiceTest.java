package com.incidentiq.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort.AiFeedbackAndCitationCounts;
import com.incidentiq.dashboard.application.port.out.DashboardQueryPort.OverviewSnapshot;
import com.incidentiq.dashboard.application.usecase.DashboardAggregationService;
import com.incidentiq.dashboard.domain.model.DashboardModels.AiDashboardSummary;
import com.incidentiq.dashboard.domain.model.DashboardModels.DashboardOverview;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult.ResponseTimeDistribution;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.KnowledgeStatisticsSummary;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class DashboardAggregationServiceTest {

    @Test
    void computesOverviewAndAiSummaryWithProjectRbacAndRoundedErrorRate() {
        UUID projectId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant fixedNow = Instant.parse("2026-12-07T10:00:00Z");

        ProjectAccessPort accessPort = Mockito.mock(ProjectAccessPort.class);
        DashboardQueryPort queryPort = Mockito.mock(DashboardQueryPort.class);
        IncidentManagementUseCase incidentUseCase = Mockito.mock(IncidentManagementUseCase.class);
        ProjectAiManagementUseCase aiUseCase = Mockito.mock(ProjectAiManagementUseCase.class);
        ManageKnowledgeUseCase knowledgeUseCase = Mockito.mock(ManageKnowledgeUseCase.class);

        when(accessPort.requireAccess(projectId, userId, ProjectPermission.VIEW_DASHBOARD))
                .thenReturn(new ProjectAccessContext(projectId, ProjectStatus.ACTIVE, ProjectRole.VIEWER));
        when(incidentUseCase.getStatistics(eq(projectId), eq(userId), any(), any()))
                .thenReturn(new IncidentStatisticsResult(
                        fixedNow.minusSeconds(86400), fixedNow,
                        10, 3, 7, 0, 1, 1,
                        35.0, 10, 120.0, 8, 540.0, 7, 300.0, 7, 10.0,
                        Map.of("CRITICAL", 1L, "HIGH", 2L),
                        Map.of(),
                        Map.of("PRODUCTION", 10L),
                        new ResponseTimeDistribution(5, 2, 1, 4, 2, 1)
                ));
        when(queryPort.fetchOverviewSnapshot(eq(projectId), eq(userId), any(), any()))
                .thenReturn(new OverviewSnapshot(1, 2, 4, 2500, 125, 6));
        when(aiUseCase.getUsage(eq(projectId), eq(userId), any(), any()))
                .thenReturn(new ProjectUsageSummary(12, 10, 2, 12, 30000, 18000, 48000, new BigDecimal("0.0450"), Map.of("TEST", 48000L)));
        when(knowledgeUseCase.getStatistics(projectId, userId))
                .thenReturn(new KnowledgeStatisticsSummary(9, 7, 1, 0, 0, 140, 12, 5000L));
        when(queryPort.fetchAiFeedbackAndCitationCounts(eq(projectId), any(), any()))
                .thenReturn(new AiFeedbackAndCitationCounts(8, 1, 24));

        DashboardAggregationService service = new DashboardAggregationService(
                accessPort, queryPort, incidentUseCase, aiUseCase, knowledgeUseCase,
                (e, d) -> {}, Clock.fixed(fixedNow, ZoneOffset.UTC)
        );

        DashboardOverview overview = service.getOverview(projectId, userId, DashboardTimeRange.LAST_24H);
        assertThat(overview.activeIncidents()).isEqualTo(3);
        assertThat(overview.errorRatePercent()).isEqualTo(5.0);
        assertThat(overview.aiAnalysesCompleted()).isEqualTo(10);
        assertThat(overview.knowledgeDocumentsIndexed()).isEqualTo(7);
        assertThat(overview.recentUnreadNotifications()).isEqualTo(6);

        AiDashboardSummary ai = service.getAiSummary(projectId, userId, DashboardTimeRange.LAST_30D);
        assertThat(ai.helpfulFeedbackCount()).isEqualTo(8);
        assertThat(ai.retrievalCitationsCount()).isEqualTo(24);
        assertThat(ai.knowledgeChunksTotal()).isEqualTo(140);

        verify(accessPort, times(2)).requireAccess(projectId, userId, ProjectPermission.VIEW_DASHBOARD);
    }
}
