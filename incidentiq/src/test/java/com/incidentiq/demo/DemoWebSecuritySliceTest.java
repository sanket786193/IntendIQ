package com.incidentiq.demo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.demo.application.port.in.DemoSessionUseCase;
import com.incidentiq.demo.application.port.in.DemoSessionUseCase.CreatedDemoSession;
import com.incidentiq.demo.domain.model.DemoModels.DemoQuotaState;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import com.incidentiq.demo.domain.model.DemoScenarioType;
import com.incidentiq.demo.domain.model.DemoWorkspaceException;
import com.incidentiq.demo.domain.model.DemoWorkspaceException.Reason;
import com.incidentiq.demo.infrastructure.web.controller.DemoController;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = DemoController.class)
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
@TestPropertySource(properties = "incidentiq.demo.enabled=true")
@ActiveProfiles("test")
class DemoWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private DemoSessionUseCase demoUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void permitsOptInDemoSessionCreationEnforcesTokenAndMapsRateLimit() throws Exception {
        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-15T10:00:00Z");
        DemoSessionSnapshot snap = new DemoSessionSnapshot(
                sessionId, "Commerce Platform", "demo_1234", "DETERMINISTIC_DEMONSTRATION",
                now, now.plusSeconds(1800), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), new DemoQuotaState(0, 12, 0, 5)
        );
        when(demoUseCase.createSession(any())).thenReturn(new CreatedDemoSession("iiq_demo_secret", snap));

        mockMvc.perform(post("/api/v1/demo/sessions"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.demoToken").value("iiq_demo_secret"))
                .andExpect(jsonPath("$.snapshot.projectName").value("Commerce Platform"));

        when(demoUseCase.getSnapshot(eq(sessionId), eq("wrong")))
                .thenThrow(new DemoWorkspaceException("Invalid demo session token", Reason.FORBIDDEN));

        mockMvc.perform(get("/api/v1/demo/sessions/{id}", sessionId)
                        .header(DemoController.DEMO_TOKEN_HEADER, "wrong"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        when(demoUseCase.simulateScenario(eq(sessionId), eq("iiq_demo_secret"), eq(DemoScenarioType.DB_EXHAUSTION), any()))
                .thenThrow(new DemoWorkspaceException("Rate limit exceeded", Reason.RATE_LIMITED, 15));

        mockMvc.perform(post("/api/v1/demo/sessions/{id}/simulate", sessionId)
                        .header(DemoController.DEMO_TOKEN_HEADER, "iiq_demo_secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":\"DB_EXHAUSTION\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "15"));

        // Protected management endpoints MUST still return 401 without JWT
        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isUnauthorized());
    }
}
