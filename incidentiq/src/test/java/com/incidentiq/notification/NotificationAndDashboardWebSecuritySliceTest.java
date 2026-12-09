package com.incidentiq.notification;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.dashboard.application.port.in.GetDashboardMetricsUseCase;
import com.incidentiq.dashboard.domain.model.DashboardModels.DashboardOverview;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import com.incidentiq.dashboard.infrastructure.web.controller.DashboardController;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.domain.exception.NotificationValidationException;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.infrastructure.sse.SseNotificationBrokerAdapter;
import com.incidentiq.notification.infrastructure.web.NotificationController;
import com.incidentiq.notification.infrastructure.web.ProjectEventsStreamController;
import com.incidentiq.notification.infrastructure.web.ProjectNotificationController;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@WebMvcTest(controllers = {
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
        CorrelationIdFilter.class
})
@ActiveProfiles("test")
class NotificationAndDashboardWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private ManageNotificationsUseCase notificationsUseCase;
    @MockitoBean private SecretCipherPort secretCipherPort;
    @MockitoBean private SseNotificationBrokerAdapter sseBroker;
    @MockitoBean private GetDashboardMetricsUseCase dashboardUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID PROJECT_ID = UUID.randomUUID();

    @Test
    @DisplayName("Notification, integration secret masking, SSE stream & Dashboard RBAC enforced cleanly")
    void enforcesAuthRbacMaskingAndSseSecurity() throws Exception {
        // 1. Unauthenticated requests rejected with 401 across notifications, SSE & dashboard
        mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/projects/{p}/events/stream", PROJECT_ID)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/projects/{p}/dashboard/overview", PROJECT_ID)).andExpect(status().isUnauthorized());

        // 2. Notification inbox & secret masking in integration responses
        Notification sample = new Notification(
                UUID.randomUUID(), PROJECT_ID, USER_ID, "INCIDENT_CREATED", UUID.randomUUID(),
                "INCIDENT", UUID.randomUUID(), UUID.randomUUID(), NotificationSeverity.CRITICAL,
                "DB Outage", "HikariPool timeout", "/projects/" + PROJECT_ID + "/incidents/1",
                Map.of(), NotificationReadStatus.UNREAD, null, Instant.now()
        );
        when(notificationsUseCase.listUserNotifications(eq(USER_ID), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PagedResponse<>(List.of(sample), 0, 20, 1, 1, true, true));

        mockMvc.perform(get("/api/v1/notifications")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("DB Outage"));

        ProjectNotificationIntegration createdInt = new ProjectNotificationIntegration(
                UUID.randomUUID(), PROJECT_ID, NotificationChannel.WEBHOOK, "PagerBridge",
                "cipher-url", "cipher-secret", NotificationPreference.DEFAULT_EVENT_TYPES,
                NotificationSeverity.HIGH, true, USER_ID, Instant.now(), Instant.now(), 0L
        );
        when(notificationsUseCase.createIntegration(any())).thenReturn(createdInt);
        when(secretCipherPort.decrypt("cipher-url")).thenReturn("https://hooks.vendor.com/secret/token-12345");

        mockMvc.perform(post("/api/v1/projects/{p}/notifications/integrations", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelType": "WEBHOOK",
                                  "name": "PagerBridge",
                                  "targetUrl": "https://hooks.vendor.com/secret/token-12345",
                                  "signingSecret": "whsec_rawsecret123",
                                  "subscribedEventTypes": ["INCIDENT_CREATED"],
                                  "minimumSeverity": "HIGH",
                                  "enabled": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maskedTargetUrl").value("https://hooks.vendor.com/***"))
                .andExpect(jsonPath("$.signingSecretConfigured").value(true))
                .andExpect(content().string(not(containsString("whsec_rawsecret123"))))
                .andExpect(content().string(not(containsString("token-12345"))));

        // 3. VIEWER denied on integration creation (403) + SSRF validation (400)
        when(notificationsUseCase.createIntegration(any()))
                .thenThrow(new ProjectAccessDeniedException("VIEWER cannot manage notification settings"));
        mockMvc.perform(post("/api/v1/projects/{p}/notifications/integrations", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channelType\":\"SLACK\",\"name\":\"S\",\"targetUrl\":\"https://hooks.slack.com/x\"}"))
                .andExpect(status().isForbidden());

        when(notificationsUseCase.updatePreference(any()))
                .thenThrow(new NotificationValidationException("Invalid timezoneId"));
        mockMvc.perform(put("/api/v1/users/me/notification-preferences")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabledChannels": ["EMAIL"],
                                  "subscribedEventTypes": ["INCIDENT_CREATED"],
                                  "minimumSeverity": "HIGH",
                                  "quietHoursEnabled": true,
                                  "quietHoursStart": "22:00",
                                  "quietHoursEnd": "07:00",
                                  "timezoneId": "Bad/Zone",
                                  "criticalBypassQuietHours": true
                                }
                                """))
                .andExpect(status().isBadRequest());

        // 4. Dashboard overview & SSE stream accessible to authenticated project member
        when(dashboardUseCase.getOverview(eq(PROJECT_ID), eq(USER_ID), eq(DashboardTimeRange.LAST_24H)))
                .thenReturn(new DashboardOverview(
                        PROJECT_ID, "24H", Instant.now().minusSeconds(86400), Instant.now(),
                        2, 1, 1, 5, 3, 12000, 120, 1.0, 4, 8, 95.0, 420.0, 3
                ));
        mockMvc.perform(get("/api/v1/projects/{p}/dashboard/overview", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeIncidents").value(2))
                .andExpect(jsonPath("$.knowledgeDocumentsIndexed").value(8));

        when(sseBroker.openEmitter(PROJECT_ID, USER_ID)).thenReturn(new SseEmitter(60_000L));
        mockMvc.perform(get("/api/v1/projects/{p}/events/stream", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());
    }
}
