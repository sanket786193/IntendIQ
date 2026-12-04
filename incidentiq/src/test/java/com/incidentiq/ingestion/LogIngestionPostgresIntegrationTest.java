package com.incidentiq.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.ingestion.infrastructure.retention.LogRetentionService;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import com.incidentiq.service.infrastructure.persistence.entity.ServiceCredentialEntity;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestcontainersConfiguration.class)
class LogIngestionPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private LogRetentionService logRetentionService;
    @Autowired private SpringDataServiceCredentialRepository credentialRepository;
    @Autowired private SpringDataMonitoredServiceRepository serviceRepository;
    @Autowired private SpringDataProjectMemberRepository memberRepository;
    @Autowired private SpringDataProjectRepository projectRepository;
    @Autowired private SpringDataResourceAuditLogRepository resourceAuditRepository;
    @Autowired private SpringDataRefreshTokenRepository refreshTokenRepository;
    @Autowired private SpringDataUserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM log_events");
        credentialRepository.deleteAll();
        serviceRepository.deleteAll();
        memberRepository.deleteAll();
        projectRepository.deleteAll();
        resourceAuditRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void endToEndIngestionDeduplicationSanitizationConcurrencyQueryIsolationAndRetention() throws Exception {
        UserSession owner = registerAndLogin("Alice", "Owner", "ingest-owner@example.com");
        UserSession outsider = registerAndLogin("Eve", "Outsider", "ingest-outsider@example.com");

        // Create Project & Services
        String projectId = createProject(owner.jwt(), "Payments Core");
        String orderServiceId = createService(owner.jwt(), projectId, "Order Service", "PRODUCTION");
        String billingServiceId = createService(owner.jwt(), projectId, "Billing Service", "PRODUCTION");
        String outsiderProjectId = createProject(outsider.jwt(), "Outsider Project");
        String outsiderServiceId = createService(outsider.jwt(), outsiderProjectId, "External API", "PRODUCTION");

        GeneratedKey orderKey = createCredential(owner.jwt(), projectId, orderServiceId, "Order Shipper");
        GeneratedKey billingKey = createCredential(owner.jwt(), projectId, billingServiceId, "Billing Shipper");

        Instant occurred = Instant.now().minus(1, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MILLIS);

        // 1. Single ingestion + Sanitization + Server-derived Ownership + Reserved attribute stripping
        String singlePayload = """
                {
                  "eventId": "ord-evt-001",
                  "level": "WARNING",
                  "message": "Gateway retry with password=secret123 Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sigValue123456 card=4111-1111-1111-1111",
                  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
                  "spanId": "00f067aa0ba902b7",
                  "correlationId": "corr-100",
                  "exceptionType": "GatewayTimeoutException",
                  "stackTrace": "at OrderClient password=hidden",
                  "serviceVersion": "2.1.0",
                  "occurredAt": "%s",
                  "attributes": {
                    "projectId": "%s",
                    "environment": "DEV",
                    "api_key": "raw-should-redact",
                    "orderId": "ORD-9988"
                  }
                }
                """.formatted(occurred, outsiderProjectId);

        MvcResult singleRes = mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singlePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INGESTED"))
                .andExpect(jsonPath("$.eventId").value("ord-evt-001"))
                .andReturn();

        UUID logId = UUID.fromString(objectMapper.readTree(singleRes.getResponse().getContentAsString()).get("logId").asText());

        // Verify persisted PostgreSQL row values
        Map<String, Object> dbRow = jdbcTemplate.queryForMap(
                "SELECT project_id, service_id, environment, level, message, stack_trace, attributes::text AS attrs FROM log_events WHERE id = ?",
                logId
        );
        assertThat(dbRow.get("project_id").toString()).isEqualTo(projectId);
        assertThat(dbRow.get("service_id").toString()).isEqualTo(orderServiceId);
        assertThat(dbRow.get("environment")).isEqualTo("PRODUCTION");
        assertThat(dbRow.get("level")).isEqualTo("WARN");
        assertThat(dbRow.get("message").toString())
                .doesNotContain("secret123")
                .doesNotContain("4111-1111-1111-1111")
                .contains("password=[REDACTED]");
        assertThat(dbRow.get("stack_trace").toString()).contains("password=[REDACTED]");
        assertThat(dbRow.get("attrs").toString())
                .contains("\"api_key\":\"[REDACTED]\"")
                .contains("\"orderId\":\"ORD-9988\"")
                .doesNotContain(outsiderProjectId);

        // Verify throttled last_used_at update on service credential
        ServiceCredentialEntity refreshedCred = credentialRepository.findById(orderKey.credentialId()).orElseThrow();
        assertThat(refreshedCred.getLastUsedAt()).isNotNull();

        // 2. Idempotent Retry returns 200 DUPLICATE; Conflicting payload returns 409 CONFLICT
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singlePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"))
                .andExpect(jsonPath("$.logId").value(logId.toString()));

        String conflictPayload = singlePayload.replace("Gateway retry", "Tampered message");
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conflictPayload))
                .andExpect(status().isConflict());

        // 3. Same eventId in a second service is allowed and isolated
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", billingKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "ord-evt-001",
                                  "level": "ERROR",
                                  "message": "Billing failure for order",
                                  "occurredAt": "%s"
                                }
                                """.formatted(occurred)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INGESTED"));

        // 4. Batch Ingestion with partial acceptance + DB duplicate + in-batch duplicate + in-batch conflict
        String batchPayload = """
                {
                  "batchId": "batch-pg-01",
                  "logs": [
                    { "eventId": "ord-evt-001", "level": "WARNING", "message": "Gateway retry with password=secret123 Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sigValue123456 card=4111-1111-1111-1111", "traceId": "4bf92f3577b34da6a3ce929d0e0e4736", "spanId": "00f067aa0ba902b7", "correlationId": "corr-100", "exceptionType": "GatewayTimeoutException", "stackTrace": "at OrderClient password=hidden", "serviceVersion": "2.1.0", "occurredAt": "%s", "attributes": { "api_key": "raw-should-redact", "orderId": "ORD-9988" } },
                    { "eventId": "ord-evt-002", "level": "ERROR", "message": "PostgreSQL deadlock detected", "traceId": "4bf92f3577b34da6a3ce929d0e0e4736", "occurredAt": "%s" },
                    { "eventId": "ord-evt-003", "level": "INFO", "message": "Order settled", "occurredAt": "%s" },
                    { "eventId": "ord-evt-002", "level": "ERROR", "message": "PostgreSQL deadlock detected", "traceId": "4bf92f3577b34da6a3ce929d0e0e4736", "occurredAt": "%s" },
                    { "eventId": "ord-evt-bad", "level": "FATAL_INVALID", "message": "Invalid level", "occurredAt": "%s" },
                    { "eventId": "ord-evt-003", "level": "INFO", "message": "Different body conflict", "occurredAt": "%s" }
                  ]
                }
                """.formatted(
                occurred,
                occurred.plusSeconds(1),
                occurred.plusSeconds(2),
                occurred.plusSeconds(1),
                occurred.plusSeconds(3),
                occurred.plusSeconds(2)
        );

        mockMvc.perform(post("/api/v1/logs/ingest/batch")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(6))
                .andExpect(jsonPath("$.inserted").value(2))
                .andExpect(jsonPath("$.duplicates").value(2))
                .andExpect(jsonPath("$.rejected").value(2))
                .andExpect(jsonPath("$.errors.length()").value(2));

        // 5. Concurrent single duplicate ingestion race (one 201, one 200)
        String racePayload = """
                {
                  "eventId": "race-evt-001",
                  "level": "ERROR",
                  "message": "Concurrent event",
                  "occurredAt": "%s"
                }
                """.formatted(occurred.plusSeconds(5));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> raceFutures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            raceFutures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return mockMvc.perform(post("/api/v1/logs/ingest")
                                .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(racePayload))
                        .andReturn().getResponse().getStatus();
            }));
        }
        ready.await();
        go.countDown();
        List<Integer> raceCodes = List.of(raceFutures.get(0).get(), raceFutures.get(1).get());
        pool.shutdown();
        assertThat(raceCodes).containsExactlyInAnyOrder(201, 200);

        // 6. Security Isolation + Query Filtering + Cursor Pagination
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(racePayload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/logs")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.jwt()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .param("serviceId", outsiderServiceId))
                .andExpect(status().isNotFound());

        // Paginate across Order Service logs (limit=2)
        MvcResult page1Res = mockMvc.perform(get("/api/v1/projects/" + projectId + "/services/" + orderServiceId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn();
        JsonNode page1Json = objectMapper.readTree(page1Res.getResponse().getContentAsString());
        String nextCursor = page1Json.get("nextCursor").asText();

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/services/" + orderServiceId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .param("cursor", nextCursor)
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.hasMore").value(false));

        // Filter by keyword + traceId + retrieve single detail
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .param("level", "ERROR")
                        .param("traceId", "4bf92f3577b34da6a3ce929d0e0e4736")
                        .param("messageKeyword", "deadlock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].eventId").value("ord-evt-002"));

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/logs/" + logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("Order Service"))
                .andExpect(jsonPath("$.attributes.api_key").value("[REDACTED]"));

        // 7. Retention Cleanup removes only logs older than configured retention window
        jdbcTemplate.update(
                "UPDATE log_events SET ingested_at = ? WHERE id = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(45),
                logId
        );
        LogRetentionService.RetentionRunResult retentionResult = logRetentionService.purgeExpiredLogs();
        assertThat(retentionResult.deletedCount()).isEqualTo(1L);

        // 8. Lifecycle & Credential Revocation enforcement
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + orderServiceId + "/credentials/" + orderKey.credentialId() + "/revoke")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", orderKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(racePayload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + billingServiceId + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", billingKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(racePayload))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + billingServiceId + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", billingKey.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(racePayload))
                .andExpect(status().isUnauthorized());
    }

    private UserSession registerAndLogin(String first, String last, String email) throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "%s",
                                  "lastName": "%s",
                                  "email": "%s",
                                  "password": "very strong test passphrase"
                                }
                                """.formatted(first, last, email)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID userId = UUID.fromString(objectMapper.readTree(reg.getResponse().getContentAsString()).get("id").asText());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "very strong test passphrase"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        String jwt = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        return new UserSession(userId, jwt);
    }

    private String createProject(String jwt, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"Integration test project\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private String createService(String jwt, String projectId, String name, String env) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"environment\":\"" + env + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private GeneratedKey createCredential(String jwt, String projectId, String serviceId, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"expiresInDays\":90}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return new GeneratedKey(
                UUID.fromString(json.get("credentialId").asText()),
                json.get("apiKey").asText()
        );
    }

    private record UserSession(UUID userId, String jwt) {
    }

    private record GeneratedKey(UUID credentialId, String apiKey) {
    }
}
