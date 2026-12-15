package com.incidentiq.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.analysis.application.port.in.AnalysisQueryAndFeedbackUseCase;
import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase;
import com.incidentiq.analysis.infrastructure.web.controller.AnalysisController;
import com.incidentiq.analysis.infrastructure.web.controller.ProjectAiController;
import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.auth.application.port.in.ChangePasswordUseCase;
import com.incidentiq.auth.application.port.in.LoginUseCase;
import com.incidentiq.auth.application.port.in.LogoutUseCase;
import com.incidentiq.auth.application.port.in.RefreshTokenUseCase;
import com.incidentiq.auth.application.port.in.RegisterUserUseCase;
import com.incidentiq.auth.infrastructure.web.controller.AuthController;
import com.incidentiq.common.config.OpenApiConfig;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.dashboard.application.port.in.GetDashboardMetricsUseCase;
import com.incidentiq.dashboard.infrastructure.web.controller.DashboardController;
import com.incidentiq.detection.application.port.in.DetectionManagementUseCase;
import com.incidentiq.detection.infrastructure.web.controller.DetectionHistoryController;
import com.incidentiq.detection.infrastructure.web.controller.DetectionRuleController;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.infrastructure.web.controller.IncidentCollaborationController;
import com.incidentiq.incident.infrastructure.web.controller.IncidentController;
import com.incidentiq.ingestion.application.port.in.GetLogUseCase;
import com.incidentiq.ingestion.application.port.in.IngestBatchLogsUseCase;
import com.incidentiq.ingestion.application.port.in.IngestLogUseCase;
import com.incidentiq.ingestion.application.port.in.SearchLogsUseCase;
import com.incidentiq.ingestion.infrastructure.web.controller.LogIngestionController;
import com.incidentiq.ingestion.infrastructure.web.controller.LogQueryController;
import com.incidentiq.messaging.application.port.in.ReplayFailedEventUseCase;
import com.incidentiq.messaging.infrastructure.replay.AdminEventReplayController;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.infrastructure.sse.SseNotificationBrokerAdapter;
import com.incidentiq.notification.infrastructure.web.NotificationController;
import com.incidentiq.notification.infrastructure.web.ProjectEventsStreamController;
import com.incidentiq.notification.infrastructure.web.ProjectNotificationController;
import com.incidentiq.project.application.port.in.AddProjectMemberUseCase;
import com.incidentiq.project.application.port.in.ArchiveProjectUseCase;
import com.incidentiq.project.application.port.in.CreateProjectUseCase;
import com.incidentiq.project.application.port.in.GetProjectUseCase;
import com.incidentiq.project.application.port.in.ListProjectAuditLogsUseCase;
import com.incidentiq.project.application.port.in.ListProjectMembersUseCase;
import com.incidentiq.project.application.port.in.ListProjectsUseCase;
import com.incidentiq.project.application.port.in.RemoveProjectMemberUseCase;
import com.incidentiq.project.application.port.in.RestoreProjectUseCase;
import com.incidentiq.project.application.port.in.TransferProjectOwnershipUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectMemberRoleUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectUseCase;
import com.incidentiq.project.infrastructure.web.controller.ProjectController;
import com.incidentiq.project.infrastructure.web.controller.ProjectMembershipController;
import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.in.SearchKnowledgeUseCase;
import com.incidentiq.rag.infrastructure.web.controller.KnowledgeController;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.service.application.port.in.ArchiveServiceUseCase;
import com.incidentiq.service.application.port.in.DisableServiceUseCase;
import com.incidentiq.service.application.port.in.EnableServiceUseCase;
import com.incidentiq.service.application.port.in.GenerateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.GetServiceUseCase;
import com.incidentiq.service.application.port.in.ListServiceCredentialsUseCase;
import com.incidentiq.service.application.port.in.ListServicesUseCase;
import com.incidentiq.service.application.port.in.RegisterServiceUseCase;
import com.incidentiq.service.application.port.in.RevokeServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.RotateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.UpdateServiceUseCase;
import com.incidentiq.service.infrastructure.web.controller.ServiceController;
import com.incidentiq.service.infrastructure.web.controller.ServiceCredentialController;
import com.incidentiq.user.application.port.in.GetCurrentUserUseCase;
import com.incidentiq.user.application.port.in.ListUsersUseCase;
import com.incidentiq.user.infrastructure.web.controller.AdminUserController;
import com.incidentiq.user.infrastructure.web.controller.UserProfileController;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(controllers = {
        AuthController.class,
        UserProfileController.class,
        AdminUserController.class,
        ProjectController.class,
        ProjectMembershipController.class,
        ServiceController.class,
        ServiceCredentialController.class,
        LogIngestionController.class,
        LogQueryController.class,
        AdminEventReplayController.class,
        DetectionRuleController.class,
        DetectionHistoryController.class,
        IncidentController.class,
        IncidentCollaborationController.class,
        AnalysisController.class,
        ProjectAiController.class,
        KnowledgeController.class,
        NotificationController.class,
        ProjectNotificationController.class,
        ProjectEventsStreamController.class,
        DashboardController.class
})
@Import({
        SecurityConfig.class,
        JwtConfig.class,
        JwtRoleConverter.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        ClockConfig.class,
        CorrelationIdFilter.class,
        OpenApiConfig.class,
        SpringDocConfiguration.class,
        SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class,
        SwaggerUiConfigProperties.class
})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=false"
})
class OpenApiSpecExportTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private RegisterUserUseCase registerUserUseCase;
    @MockitoBean private LoginUseCase loginUseCase;
    @MockitoBean private RefreshTokenUseCase refreshTokenUseCase;
    @MockitoBean private LogoutUseCase logoutUseCase;
    @MockitoBean private ChangePasswordUseCase changePasswordUseCase;
    @MockitoBean private GetCurrentUserUseCase getCurrentUserUseCase;
    @MockitoBean private ListUsersUseCase listUsersUseCase;
    @MockitoBean private CreateProjectUseCase createProjectUseCase;
    @MockitoBean private GetProjectUseCase getProjectUseCase;
    @MockitoBean private ListProjectsUseCase listProjectsUseCase;
    @MockitoBean private UpdateProjectUseCase updateProjectUseCase;
    @MockitoBean private ArchiveProjectUseCase archiveProjectUseCase;
    @MockitoBean private RestoreProjectUseCase restoreProjectUseCase;
    @MockitoBean private ListProjectAuditLogsUseCase listProjectAuditLogsUseCase;
    @MockitoBean private ListProjectMembersUseCase listProjectMembersUseCase;
    @MockitoBean private AddProjectMemberUseCase addProjectMemberUseCase;
    @MockitoBean private UpdateProjectMemberRoleUseCase updateProjectMemberRoleUseCase;
    @MockitoBean private RemoveProjectMemberUseCase removeProjectMemberUseCase;
    @MockitoBean private TransferProjectOwnershipUseCase transferProjectOwnershipUseCase;
    @MockitoBean private RegisterServiceUseCase registerServiceUseCase;
    @MockitoBean private GetServiceUseCase getServiceUseCase;
    @MockitoBean private ListServicesUseCase listServicesUseCase;
    @MockitoBean private UpdateServiceUseCase updateServiceUseCase;
    @MockitoBean private EnableServiceUseCase enableServiceUseCase;
    @MockitoBean private DisableServiceUseCase disableServiceUseCase;
    @MockitoBean private ArchiveServiceUseCase archiveServiceUseCase;
    @MockitoBean private GenerateServiceCredentialUseCase generateCredentialUseCase;
    @MockitoBean private ListServiceCredentialsUseCase listCredentialsUseCase;
    @MockitoBean private RotateServiceCredentialUseCase rotateCredentialUseCase;
    @MockitoBean private RevokeServiceCredentialUseCase revokeCredentialUseCase;
    @MockitoBean private IngestLogUseCase ingestLogUseCase;
    @MockitoBean private IngestBatchLogsUseCase ingestBatchLogsUseCase;
    @MockitoBean private SearchLogsUseCase searchLogsUseCase;
    @MockitoBean private GetLogUseCase getLogUseCase;
    @MockitoBean private ReplayFailedEventUseCase replayFailedEventUseCase;
    @MockitoBean private DetectionManagementUseCase detectionManagementUseCase;
    @MockitoBean private IncidentManagementUseCase incidentManagementUseCase;
    @MockitoBean private IncidentCollaborationUseCase incidentCollaborationUseCase;
    @MockitoBean private RequestInvestigationUseCase requestInvestigationUseCase;
    @MockitoBean private AnalysisQueryAndFeedbackUseCase analysisQueryAndFeedbackUseCase;
    @MockitoBean private ProjectAiManagementUseCase projectAiManagementUseCase;
    @MockitoBean private ManageKnowledgeUseCase manageKnowledgeUseCase;
    @MockitoBean private ExecuteIndexingUseCase executeIndexingUseCase;
    @MockitoBean private SearchKnowledgeUseCase searchKnowledgeUseCase;
    @MockitoBean private ManageNotificationsUseCase manageNotificationsUseCase;
    @MockitoBean private SecretCipherPort secretCipherPort;
    @MockitoBean private SseNotificationBrokerAdapter sseNotificationBrokerAdapter;
    @MockitoBean private GetDashboardMetricsUseCase getDashboardMetricsUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void generatesCompleteOpenApiSpecificationAndExportsToDocs() throws Exception {
        String rawJson = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        ObjectMapper mapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .build();
        JsonNode root = mapper.readTree(rawJson);

        assertThat(root.path("openapi").asText()).startsWith("3.");
        assertThat(root.path("info").path("title").asText()).isEqualTo("IncidentIQ API");
        JsonNode paths = root.path("paths");
        assertThat(paths.has("/api/v1/auth/login")).isTrue();
        assertThat(paths.has("/api/v1/projects")).isTrue();
        assertThat(paths.has("/api/v1/logs/ingest")).isTrue();
        assertThat(paths.has("/api/v1/projects/{projectId}/incidents")).isTrue();
        assertThat(paths.has("/api/v1/projects/{projectId}/incidents/{incidentId}/analyses")).isTrue();
        assertThat(paths.has("/api/v1/projects/{projectId}/knowledge/search")).isTrue();
        assertThat(paths.has("/api/v1/notifications")).isTrue();
        assertThat(paths.has("/api/v1/projects/{projectId}/dashboard/overview")).isTrue();
        assertThat(paths.size()).isGreaterThanOrEqualTo(50);
        assertThat(rawJson).doesNotContain("\"name\":\"jwt\"");

        Path outputPath = Path.of("docs", "api", "openapi.json");
        Files.createDirectories(outputPath.getParent());
        Files.writeString(outputPath, mapper.writeValueAsString(root), StandardCharsets.UTF_8);
    }
}
