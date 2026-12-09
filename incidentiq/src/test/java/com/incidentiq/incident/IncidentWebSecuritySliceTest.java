package com.incidentiq.incident;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase.PostmortemReportResult;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.application.result.IncidentPageResult;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult.ResponseTimeDistribution;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.IncidentRelationship;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import com.incidentiq.incident.infrastructure.web.controller.IncidentCollaborationController;
import com.incidentiq.incident.infrastructure.web.controller.IncidentController;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

@WebMvcTest(controllers = {IncidentController.class, IncidentCollaborationController.class})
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
class IncidentWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;

    @MockitoBean private IncidentManagementUseCase managementUseCase;
    @MockitoBean private IncidentCollaborationUseCase collaborationUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void enforcesJwtSecurityRbacAndProblemDetailsOnIncidentEndpoints() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-04T12:00:00Z");

        // Unauthenticated request rejected with 401
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents"))
                .andExpect(status().isUnauthorized());

        // Service API key cannot access human incident APIs
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents")
                        .header("X-IncidentIQ-API-Key", "iiq_prod_abc.secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(managementUseCase, collaborationUseCase);

        String jwt = issueToken(userId, List.of("USER"));

        IncidentResult sample = new IncidentResult(
                incidentId, "INC-000042", projectId, serviceId, "Payment Service", "PRODUCTION",
                "Database timeout", "Desc", IncidentSource.AUTOMATIC, IncidentStatus.OPEN,
                IncidentSeverity.HIGH, IncidentSeverity.HIGH, null, null,
                null, null, null, null, 2, now, now, null, null, null, null, now, 0, null, now, 0L
        );

        when(managementUseCase.listIncidents(any()))
                .thenReturn(new IncidentPageResult(List.of(sample), 0, 50, 1, 1, null, true, true, false));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents?status=OPEN&severity=HIGH")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reference").value("INC-000042"))
                .andExpect(jsonPath("$.totalElements").value(1));

        // Invalid status filter returns 400 ProblemDetail
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents?status=NOT_A_REAL_STATUS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isBadRequest());

        // Statistics endpoint matches static path before /{incidentId}
        when(managementUseCase.getStatistics(eq(projectId), eq(userId), any(), any()))
                .thenReturn(new IncidentStatisticsResult(
                        now.minusSeconds(86400), now, 5, 1, 4, 0, 0, 0,
                        15.0, 3, 120.0, 4, 900.0, 4, 420.0, 3, 0.0,
                        Map.of("HIGH", 5L), Map.of("Payment Service", 5L), Map.of("PRODUCTION", 5L),
                        new ResponseTimeDistribution(4, 0, 0, 2, 2, 0)
                ));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/statistics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meanTimeToAcknowledgeSeconds").value(120.0));

        // VIEWER mutation returns 403 ProblemDetail
        when(managementUseCase.acknowledge(eq(projectId), eq(incidentId), eq(userId), any()))
                .thenThrow(new ProjectAccessDeniedException("VIEWER cannot acknowledge incidents"));
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + incidentId + "/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());

        // Optimistic version conflict returns 409 Conflict
        when(managementUseCase.mitigate(eq(projectId), eq(incidentId), eq(userId), any(), eq(1L)))
                .thenThrow(new IncidentVersionConflictException("Version conflict"));
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + incidentId + "/mitigate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Pool restarted\",\"expectedVersion\":1}"))
                .andExpect(status().isConflict());

        // PATCH attempting arbitrary status mutation returns 400 ProblemDetail
        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/incidents/" + incidentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"title\":\"Bypass attempt\"}"))
                .andExpect(status().isBadRequest());

        // Assignment & relationship history + enriched postmortem endpoints
        when(collaborationUseCase.listAssignments(projectId, incidentId, userId)).thenReturn(List.of(
                new IncidentAssignment(UUID.randomUUID(), incidentId, null, userId, userId, "Primary", now)
        ));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + incidentId + "/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newAssigneeId").value(userId.toString()));

        when(collaborationUseCase.listRelationships(projectId, incidentId, userId)).thenReturn(List.of(
                new IncidentRelationship(incidentId, UUID.randomUUID(), IncidentRelationshipType.RELATED_TO, "Same DB", userId, now)
        ));
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + incidentId + "/relationships")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].relationshipType").value("RELATED_TO"));

        IncidentPostmortem pm = new IncidentPostmortem(
                UUID.randomUUID(), incidentId, UUID.randomUUID(), "Summary", null, null, null,
                null, null, null, null, List.of(), null, null, PostmortemStatus.DRAFT,
                userId, userId, now, now, 0L
        );
        when(collaborationUseCase.savePostmortem(any())).thenReturn(new PostmortemReportResult(
                pm, "INC-000042", now, null, List.of(new IncidentTimelineEntry(
                UUID.randomUUID(), incidentId, IncidentTimelineEventType.INCIDENT_CREATED,
                ActorType.SYSTEM, UUID.randomUUID(), null, IncidentStatus.OPEN,
                "Created", Map.of(), null, null, now, now
        ))
        ));
        mockMvc.perform(put("/api/v1/projects/" + projectId + "/incidents/" + incidentId + "/postmortem")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Summary\",\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentReference").value("INC-000042"))
                .andExpect(jsonPath("$.timeline[0].eventType").value("INCIDENT_CREATED"));
    }

    private String issueToken(UUID userId, List<String> roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .audience(List.of("incidentiq-api"))
                .subject(userId.toString())
                .claim("email", "responder@example.com")
                .claim("roles", roles)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }
}
