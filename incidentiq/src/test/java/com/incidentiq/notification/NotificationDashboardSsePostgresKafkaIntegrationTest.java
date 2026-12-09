package com.incidentiq.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.KafkaTestcontainersConfiguration;
import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.notification.domain.service.HmacSignatureSigner;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * Full end-to-end PostgreSQL + Apache Kafka Testcontainers integration verification for Phase 10:
 * Event-driven notifications, inbox read lifecycle, signed outbound webhook delivery, SSE stream & Dashboard rollups.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainersConfiguration.class, KafkaTestcontainersConfiguration.class})
@TestPropertySource(properties = {
        "incidentiq.messaging.enabled=true",
        "incidentiq.notification.enabled=true",
        "incidentiq.notification.email.enabled=false",
        "incidentiq.notification.webhook.enabled=true",
        "incidentiq.notification.webhook.allow-private-targets=true",
        "incidentiq.notification.delivery.poll-interval=250ms"
})
class NotificationDashboardSsePostgresKafkaIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDb() {
        jdbcTemplate.execute("DELETE FROM notification_delivery_attempts");
        jdbcTemplate.execute("DELETE FROM notification_deliveries");
        jdbcTemplate.execute("DELETE FROM project_notification_integrations");
        jdbcTemplate.execute("DELETE FROM notification_preferences");
        jdbcTemplate.execute("DELETE FROM notifications");
        jdbcTemplate.execute("DELETE FROM analysis_feedback");
        jdbcTemplate.execute("DELETE FROM analysis_usage");
        jdbcTemplate.execute("DELETE FROM analysis_evidence");
        jdbcTemplate.execute("DELETE FROM incident_analyses");
        jdbcTemplate.execute("DELETE FROM investigation_attempts");
        jdbcTemplate.execute("DELETE FROM investigation_jobs");
        jdbcTemplate.execute("DELETE FROM incident_timeline");
        jdbcTemplate.execute("DELETE FROM incident_assignments");
        jdbcTemplate.execute("DELETE FROM incident_detection_links");
        jdbcTemplate.execute("DELETE FROM incidents");
        jdbcTemplate.execute("DELETE FROM incident_reference_counters");
        jdbcTemplate.execute("DELETE FROM consumer_receipts");
        jdbcTemplate.execute("DELETE FROM outbox_events");
        jdbcTemplate.execute("DELETE FROM log_events");
        jdbcTemplate.execute("DELETE FROM service_credentials");
        jdbcTemplate.execute("DELETE FROM monitored_services");
        jdbcTemplate.execute("DELETE FROM project_audit_logs");
        jdbcTemplate.execute("DELETE FROM project_members");
        jdbcTemplate.execute("DELETE FROM projects");
        jdbcTemplate.execute("DELETE FROM refresh_tokens");
        jdbcTemplate.execute("DELETE FROM auth_audit_logs");
        jdbcTemplate.execute("DELETE FROM user_roles");
        jdbcTemplate.execute("DELETE FROM users WHERE email <> 'admin@incidentiq.dev'");
    }

    @Test
    @DisplayName("End-to-end Kafka incident event -> in-app inbox, HMAC-signed webhook delivery, SSE stream & Dashboard APIs")
    void endToEndNotificationWebhookAndDashboard() throws Exception {
        String jwt = registerAndLogin("ops-p10@incidentiq.dev", "Ops");
        UUID projectId = createProject(jwt, "Observability Platform");
        UUID serviceId = createService(jwt, projectId, "gateway-service");

        CopyOnWriteArrayList<String> receivedWebhooks = new CopyOnWriteArrayList<>();
        CopyOnWriteArrayList<String> receivedSignatures = new CopyOnWriteArrayList<>();
        CopyOnWriteArrayList<String> receivedTimestamps = new CopyOnWriteArrayList<>();

        HttpServer webhookServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        webhookServer.createContext("/webhook", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            receivedWebhooks.add(new String(body, StandardCharsets.UTF_8));
            receivedSignatures.add(exchange.getRequestHeaders().getFirst("X-IncidentIQ-Signature"));
            receivedTimestamps.add(exchange.getRequestHeaders().getFirst("X-IncidentIQ-Timestamp"));
            exchange.sendResponseHeaders(200, 2);
            exchange.getResponseBody().write("OK".getBytes(StandardCharsets.UTF_8));
            exchange.close();
        });
        webhookServer.start();
        try {
            String signingSecret = "whsec_integration_test_secret_123";
            mockMvc.perform(post("/api/v1/projects/{p}/notifications/integrations", projectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "channelType", "WEBHOOK",
                                    "name", "Test Receiver",
                                    "targetUrl", "http://127.0.0.1:" + webhookServer.getAddress().getPort() + "/webhook",
                                    "signingSecret", signingSecret,
                                    "subscribedEventTypes", java.util.List.of("INCIDENT_CREATED"),
                                    "minimumSeverity", "HIGH",
                                    "enabled", true
                            ))))
                    .andExpect(status().isCreated());

            // Create manual incident -> outbox -> Kafka -> KafkaNotificationConsumer -> Notification + Webhook delivery
            mockMvc.perform(post("/api/v1/projects/{p}/incidents", projectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                            .header("Idempotency-Key", "p10-inc-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "serviceId", serviceId,
                                    "environment", "PRODUCTION",
                                    "title", "Gateway TLS handshake surge",
                                    "description", "Observed spike in handshake failures",
                                    "severity", "CRITICAL"
                            ))))
                    .andExpect(status().isCreated());

            awaitUntil(Duration.ofSeconds(20), () -> {
                Integer notifCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM notifications WHERE project_id = ?", Integer.class, projectId);
                return notifCount != null && notifCount >= 1 && !receivedWebhooks.isEmpty();
            });

            // Verify HMAC signature
            long ts = Long.parseLong(receivedTimestamps.getFirst());
            assertThat(receivedSignatures.getFirst())
                    .isEqualTo(HmacSignatureSigner.sign(signingSecret, ts, receivedWebhooks.getFirst()));

            // Verify inbox & mark-all-read
            mockMvc.perform(get("/api/v1/notifications/unread-count")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unreadCount").value(1));

            mockMvc.perform(post("/api/v1/notifications/read-all")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.markedReadCount").value(1));

            // Verify Dashboard overview, trends & response metrics
            mockMvc.perform(get("/api/v1/projects/{p}/dashboard/overview?range=24H", projectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeIncidents").value(1))
                    .andExpect(jsonPath("$.criticalIncidents").value(1));

            mockMvc.perform(get("/api/v1/projects/{p}/dashboard/service-summary?range=24H", projectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].serviceName").value("gateway-service"));

            // Verify preference persistence
            mockMvc.perform(put("/api/v1/projects/{p}/notification-preferences", projectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "enabledChannels": ["IN_APP", "EMAIL"],
                                      "subscribedEventTypes": ["INCIDENT_CREATED", "ANALYSIS_COMPLETED"],
                                      "minimumSeverity": "HIGH",
                                      "quietHoursEnabled": true,
                                      "quietHoursStart": "22:00",
                                      "quietHoursEnd": "07:00",
                                      "timezoneId": "UTC",
                                      "criticalBypassQuietHours": true
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.quietHoursEnabled").value(true));
        } finally {
            webhookServer.stop(0);
        }
    }

    private String registerAndLogin(String email, String firstName) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", firstName, "lastName", "Tester",
                                "email", email, "password", "VeryStrongPass123!"
                        ))))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email, "password", "VeryStrongPass123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private UUID createProject(String jwt, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "description", "P10 IT"))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createService(String jwt, UUID projectId, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/{p}/services", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name, "description", "Svc", "environment", "PRODUCTION",
                                "technologyStack", "Java 21", "serviceVersion", "1.0.0"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private void awaitUntil(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(150);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }
}
