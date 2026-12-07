package com.incidentiq.analysis;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.analysis.application.port.in.AnalysisQueryAndFeedbackUseCase;
import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.FeedbackType;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import com.incidentiq.analysis.infrastructure.web.controller.AnalysisController;
import com.incidentiq.analysis.infrastructure.web.controller.ProjectAiController;
import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AnalysisController.class, ProjectAiController.class})
@Import({
        SecurityConfig.class,
        JwtConfig.class,
        JwtRoleConverter.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        ClockConfig.class,
        CorrelationIdFilter.class
})
@ActiveProfiles("test")
class AnalysisWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;

    @MockitoBean private RequestInvestigationUseCase requestUseCase;
    @MockitoBean private AnalysisQueryAndFeedbackUseCase queryAndFeedbackUseCase;
    @MockitoBean private ProjectAiManagementUseCase projectAiUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    @DisplayName("Enforces JWT authentication, API-key isolation, RBAC, and bean validation on analysis & AI endpoints")
    void enforcesJwtSecurityAndRbacAcrossAnalysisAndAiEndpoints() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID analysisId = UUID.randomUUID();
        UUID viewerId = UUID.randomUUID();
        UUID responderId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        // 1. Unauthenticated -> 401
        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses", projectId, incidentId))
                .andExpect(status().isUnauthorized());

        // 2. Service API Key rejected on JWT-protected project endpoints -> 401
        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses", projectId, incidentId)
                        .header("X-API-Key", "iiq_prod_abcdefghijkl.somekeysecretvalue123456789"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(requestUseCase, queryAndFeedbackUseCase, projectAiUseCase);

        String viewerJwt = signToken(viewerId, "viewer@incidentiq.dev", List.of("ROLE_MEMBER"));
        String responderJwt = signToken(responderId, "responder@incidentiq.dev", List.of("ROLE_MEMBER"));
        String ownerJwt = signToken(ownerId, "owner@incidentiq.dev", List.of("ROLE_MEMBER"));

        // 3. RESPONDER triggers manual investigation -> 202 Accepted
        InvestigationJob job = InvestigationJob.createManual(
                UUID.randomUUID(), projectId, incidentId, serviceId, "prod", "idem-web-1", "manual-1",
                com.incidentiq.analysis.domain.model.InvestigationType.ROOT_CAUSE_ANALYSIS, true, true,
                "Check pool", responderId, LlmProvider.TEST, "deterministic-test-v1", "root-cause-v1",
                3, "corr-web", Instant.now()
        );
        when(requestUseCase.requestManual(any())).thenReturn(job);

        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses", projectId, incidentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responderJwt)
                        .header("Idempotency-Key", "idem-web-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investigationType\":\"ROOT_CAUSE_ANALYSIS\",\"includeTimeline\":true}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").value(job.getId().toString()))
                .andExpect(jsonPath("$.status").value("QUEUED"));

        // 4. VIEWER denied on POST analyses -> 403
        when(requestUseCase.requestManual(argMatchUser(viewerId)))
                .thenThrow(new ProjectAccessDeniedException("Viewer cannot request AI investigations"));
        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses", projectId, incidentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investigationType\":\"ROOT_CAUSE_ANALYSIS\"}"))
                .andExpect(status().isForbidden());

        // 5. RESPONDER denied on PUT /ai/settings -> 403
        when(projectAiUseCase.updateSettings(any()))
                .thenThrow(new ProjectAccessDeniedException("Responder lacks CONFIGURE_AI"));
        mockMvc.perform(put("/api/v1/projects/{p}/ai/settings", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aiEnabled\":true}"))
                .andExpect(status().isForbidden());

        // 6. OWNER updates /ai/settings -> 200 OK; queries /ai/usage -> 200 OK
        ProjectAiSettings settings = new ProjectAiSettings(
                projectId, true, true, Set.of("HIGH", "CRITICAL"), LlmProvider.OPENAI, "gpt-4.1-mini",
                500_000L, 100, ownerId, Instant.now(), Instant.now(), 1L
        );
        org.mockito.Mockito.reset(projectAiUseCase);
        when(projectAiUseCase.updateSettings(any())).thenReturn(settings);
        when(projectAiUseCase.getUsage(eq(projectId), eq(ownerId), any(), any()))
                .thenReturn(new ProjectUsageSummary(3, 2, 1, 4, 2400, 600, 3000, new BigDecimal("0.001920"), Map.of("OPENAI", 3000L)));

        mockMvc.perform(put("/api/v1/projects/{p}/ai/settings", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aiEnabled\":true,\"preferredProvider\":\"OPENAI\",\"maxJobsPerDay\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredProvider").value("OPENAI"))
                .andExpect(jsonPath("$.maxJobsPerDay").value(100));

        mockMvc.perform(get("/api/v1/projects/{p}/ai/usage", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTokens").value(3000))
                .andExpect(jsonPath("$.completedJobs").value(2));

        // 7. Bean validation -> 400 Bad Request (rating > 5 / missing feedbackType)
        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses/{a}/feedback", projectId, incidentId, analysisId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":9}"))
                .andExpect(status().isBadRequest());

        // 8. Valid feedback -> 201 Created
        when(queryAndFeedbackUseCase.submitFeedback(any()))
                .thenReturn(new AnalysisFeedback(
                        UUID.randomUUID(), analysisId, projectId, ownerId,
                        FeedbackType.HELPFUL, 5, null, "Accurate root cause", Instant.now(), null
                ));
        mockMvc.perform(post("/api/v1/projects/{p}/incidents/{i}/analyses/{a}/feedback", projectId, incidentId, analysisId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackType\":\"HELPFUL\",\"rating\":5,\"comments\":\"Accurate root cause\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedbackType").value("HELPFUL"));
    }

    private static com.incidentiq.analysis.application.command.RequestManualInvestigationCommand argMatchUser(UUID userId) {
        return org.mockito.ArgumentMatchers.argThat(cmd -> cmd != null && userId.equals(cmd.actingUserId()));
    }

    private String signToken(UUID userId, String email, List<String> roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .audience(List.of("incidentiq-api"))
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("email", email)
                .claim("roles", roles)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }
}
