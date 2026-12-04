package com.incidentiq.detection;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.detection.application.port.in.DetectionManagementUseCase;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.detection.application.result.DetectionRuleResult;
import com.incidentiq.detection.domain.exception.DetectionRuleNotFoundException;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import com.incidentiq.detection.infrastructure.web.controller.DetectionHistoryController;
import com.incidentiq.detection.infrastructure.web.controller.DetectionRuleController;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hamcrest.Matchers;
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

@WebMvcTest(controllers = {DetectionRuleController.class, DetectionHistoryController.class})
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
class DetectionWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;

    @MockitoBean private DetectionManagementUseCase managementUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void enforcesJwtSecurityRbacAndErrorMappingOnDetectionApis() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-04T12:00:00Z");

        String createBody = """
                {
                  "name": "Repeated DB timeouts",
                  "type": "ERROR_COUNT",
                  "environment": "PRODUCTION",
                  "groupBy": "ERROR_FINGERPRINT",
                  "windowSeconds": 60,
                  "threshold": 5,
                  "severity": "HIGH",
                  "cooldownSeconds": 300
                }
                """;

        // Service API key and unauthenticated must be rejected on human detection APIs
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules")
                        .header("X-IncidentIQ-API-Key", "iiq_prod_abcd1234.secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(managementUseCase);

        String jwt = mintJwt(userId);
        when(managementUseCase.createRule(any())).thenReturn(new DetectionRuleResult(
                ruleId, projectId, null, null, "Repeated DB timeouts", null, RuleType.ERROR_COUNT,
                RuleStatus.ACTIVE, "PRODUCTION", RuleCondition.empty(), GroupingStrategy.ERROR_FINGERPRINT,
                ThresholdConfig.forErrorCount(5), 60, 1, IncidentSeverity.HIGH, 300,
                RecoveryConfig.defaultFor(RuleType.ERROR_COUNT, ThresholdConfig.forErrorCount(5)),
                null, 1, userId, now, now
        ));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, Matchers.endsWith("/detection-rules/" + ruleId)))
                .andExpect(jsonPath("$.revision").value(1));

        when(managementUseCase.disableRule(projectId, ruleId, userId))
                .thenThrow(new ProjectAccessDeniedException("Forbidden"));
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/" + ruleId + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());

        when(managementUseCase.listCandidates(any())).thenReturn(new PagedResponse<>(
                List.of(new DetectionCandidateResult(
                        UUID.randomUUID(), UUID.randomUUID(), projectId, UUID.randomUUID(), "Orders API",
                        "PRODUCTION", ruleId, 1, RuleType.ERROR_COUNT, "fp", 1, IncidentSeverity.HIGH,
                        EpisodeState.ACTIVE, "5 errors detected", 5.0, 5.0, 5L, now, now, now, now, null, null
                )),
                0, 20, 1, 1, true, true
        ));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/detections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].serviceName").value("Orders API"))
                .andExpect(jsonPath("$.content[0].state").value("ACTIVE"));

        when(managementUseCase.getRule(projectId, ruleId, userId))
                .thenThrow(new DetectionRuleNotFoundException("Not found"));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/detection-rules/" + ruleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isNotFound());

        verify(managementUseCase).getRule(eq(projectId), eq(ruleId), eq(userId));
    }

    private String mintJwt(UUID subject) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .subject(subject.toString())
                .audience(List.of("incidentiq-api"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .id(UUID.randomUUID().toString())
                .claim("roles", List.of("USER"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }
}
