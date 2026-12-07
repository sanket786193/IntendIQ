package com.incidentiq.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.KafkaTestcontainersConfiguration;
import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.detection.application.port.in.EvaluateDetectionRecoveryUseCase;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase.DetectedIncidentInput;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase.ProcessingOutcome;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainersConfiguration.class, KafkaTestcontainersConfiguration.class})
@TestPropertySource(properties = {
        "incidentiq.messaging.enabled=true",
        "incidentiq.messaging.outbox.enabled=true",
        "incidentiq.messaging.outbox.poll-interval=250ms",
        "incidentiq.messaging.consumer.enabled=true",
        "incidentiq.messaging.consumer.concurrency=1",
        "incidentiq.messaging.topics.auto-create=true",
        "incidentiq.detection.enabled=true",
        "incidentiq.detection.consumer.concurrency=1",
        "incidentiq.detection.recovery.enabled=false",
        "incidentiq.incident.enabled=true",
        "incidentiq.incident.consumer.concurrency=1"
})
class IncidentLifecyclePostgresKafkaIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ProcessDetectedIncidentUseCase detectedIncidentUseCase;
    @Autowired private EvaluateDetectionRecoveryUseCase recoveryUseCase;
    @Autowired private SpringDataServiceCredentialRepository credentialRepository;
    @Autowired private SpringDataMonitoredServiceRepository serviceRepository;
    @Autowired private SpringDataProjectMemberRepository memberRepository;
    @Autowired private SpringDataProjectRepository projectRepository;
    @Autowired private SpringDataResourceAuditLogRepository resourceAuditRepository;
    @Autowired private SpringDataRefreshTokenRepository refreshTokenRepository;
    @Autowired private SpringDataUserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM incident_relationships");
        jdbcTemplate.update("DELETE FROM incident_postmortems");
        jdbcTemplate.update("DELETE FROM incident_resolutions");
        jdbcTemplate.update("DELETE FROM incident_response_cycles");
        jdbcTemplate.update("DELETE FROM incident_evidence");
        jdbcTemplate.update("DELETE FROM incident_comments");
        jdbcTemplate.update("DELETE FROM incident_timeline");
        jdbcTemplate.update("DELETE FROM incident_assignments");
        jdbcTemplate.update("DELETE FROM incident_detection_links");
        jdbcTemplate.update("DELETE FROM incidents");
        jdbcTemplate.update("DELETE FROM incident_reference_counters");
        jdbcTemplate.update("DELETE FROM detection_evidence");
        jdbcTemplate.update("DELETE FROM detection_candidates");
        jdbcTemplate.update("DELETE FROM detection_states");
        jdbcTemplate.update("DELETE FROM detection_observations");
        jdbcTemplate.update("DELETE FROM detection_rules");
        jdbcTemplate.update("DELETE FROM processed_log_projections");
        jdbcTemplate.update("DELETE FROM consumer_receipts");
        jdbcTemplate.update("DELETE FROM outbox_events");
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
    void fullPipelineAutoCreatesIncidentEnforcesRbacDeduplicatesAndPreservesLifecycleHistory() throws Exception {
        UserSession owner = registerAndLogin("owner-inc@incidentiq.io");
        UserSession responder = registerAndLogin("responder-inc@incidentiq.io");
        UserSession viewer = registerAndLogin("viewer-inc@incidentiq.io");
        UserSession outsider = registerAndLogin("outsider-inc@incidentiq.io");

        UUID projectId = createProject(owner.jwt(), "Payment Core");
        UUID serviceId = createService(owner.jwt(), projectId, "Payment Service", "PRODUCTION");
        addMember(owner.jwt(), projectId, responder.userId(), "RESPONDER");
        addMember(owner.jwt(), projectId, viewer.userId(), "VIEWER");
        String apiKey = createCredential(owner.jwt(), projectId, serviceId, "Prod Key");

        // Initialize default ERROR_COUNT detection rule
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/defaults")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk());

        // 1. Ingest 5 DB timeout logs -> Kafka -> Detection Engine -> INCIDENT_DETECTED -> Auto Incident
        Instant now = Instant.now();
        StringBuilder batchLogs = new StringBuilder("[");
        for (int i = 0; i < 5; i++) {
            if (i > 0) batchLogs.append(',');
            batchLogs.append("""
                    {"eventId":"p7-e2e-%d","level":"ERROR","message":"Database timeout waiting for connection order=%d password=secret123","exceptionType":"SQLTimeoutException","occurredAt":"%s"}
                    """.formatted(i, 1000 + i, now.minusSeconds(10 - i).toString()));
        }
        batchLogs.append(']');

        mockMvc.perform(post("/api/v1/logs/ingest/batch")
                        .header("X-IncidentIQ-API-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchId\":\"p7-batch-1\",\"logs\":" + batchLogs + "}"))
                .andExpect(status().isCreated());

        // Wait for automatic incident creation via Kafka outbox + detection + incident consumer
        awaitCondition(Duration.ofSeconds(20), () -> count("SELECT COUNT(*) FROM incidents WHERE project_id = ?", projectId) == 1);

        Map<String, Object> incRow = jdbcTemplate.queryForMap(
                "SELECT id, status, severity, primary_detection_episode_id, primary_detection_candidate_id FROM incidents WHERE project_id = ?",
                projectId
        );
        UUID autoIncidentId = (UUID) incRow.get("id");
        UUID episodeId = (UUID) incRow.get("primary_detection_episode_id");
        UUID candidateId = (UUID) incRow.get("primary_detection_candidate_id");
        assertThat(incRow.get("status")).isEqualTo("OPEN");
        assertThat(count("SELECT COUNT(*) FROM incident_evidence WHERE incident_id = ?", autoIncidentId)).isGreaterThanOrEqualTo(1);

        // 2. Concurrent duplicate detection delivery creates zero duplicate incidents
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Callable<ProcessingOutcome>> calls = List.of(
                    () -> detectedIncidentUseCase.process(new DetectedIncidentInput(
                            UUID.randomUUID(), candidateId, episodeId, UUID.randomUUID(), 1, projectId, serviceId,
                            "PRODUCTION", "fp", "HIGH", "ERROR_COUNT", 5, 5, 60, List.of(), null, null, now),
                            "incidentiq.incidents.detected.v1", 0, 1L),
                    () -> detectedIncidentUseCase.process(new DetectedIncidentInput(
                            UUID.randomUUID(), candidateId, episodeId, UUID.randomUUID(), 1, projectId, serviceId,
                            "PRODUCTION", "fp", "HIGH", "ERROR_COUNT", 5, 5, 60, List.of(), null, null, now),
                            "incidentiq.incidents.detected.v1", 0, 2L)
            );
            for (Future<ProcessingOutcome> f : pool.invokeAll(calls)) {
                assertThat(f.get()).isEqualTo(ProcessingOutcome.EXISTING_EPISODE);
            }
        }
        assertThat(count("SELECT COUNT(*) FROM incidents WHERE project_id = ?", projectId)).isEqualTo(1);

        // 3. RBAC enforcement: outsider -> 404, VIEWER mutation -> 403
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.jwt()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isForbidden());

        // 4. Full lifecycle: acknowledge -> assign -> investigate -> note -> severity -> mitigate -> resolve -> reopen
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/assign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeUserId\":\"" + responder.userId() + "\",\"reason\":\"Payment SRE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/investigate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investigationSummary\":\"Checking pool\",\"suspectedCause\":\"Conn leak\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVESTIGATING"));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/comments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"commentType\":\"INVESTIGATION_NOTE\",\"content\":\"Pool wait queue saturated\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/severity")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"severity\":\"CRITICAL\",\"reason\":\"Customer impact confirmed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.originalSeverity").value("HIGH"));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/mitigate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Connection pool restarted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MITIGATED"));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/resolve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Connection leak patched\",\"rootCauseStatus\":\"CONFIRMED\",\"resolutionCategory\":\"CODE_FIX\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // Statistics reflect resolved cycle
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/statistics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedSampleCount").value(1));

        // Reopen starts cycle #2 and preserves prior resolution
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/reopen")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Errors returned\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.reopenCount").value(1));

        assertThat(count("SELECT COUNT(*) FROM incident_response_cycles WHERE incident_id = ?", autoIncidentId)).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM incident_resolutions WHERE incident_id = ?", autoIncidentId)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM outbox_events WHERE aggregate_id = ? AND aggregate_type = 'INCIDENT'", autoIncidentId))
                .isGreaterThanOrEqualTo(6);

        // Detection recovery must NOT auto-close the reopened OPEN incident
        recoveryUseCase.evaluateActiveRecoveries();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM incidents WHERE id = ?", String.class, autoIncidentId))
                .isEqualTo("OPEN");

        // Save postmortem & check timeline + enriched postmortem fields
        mockMvc.perform(put("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/postmortem")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Payment DB pool postmortem\",\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentReference").isNotEmpty())
                .andExpect(jsonPath("$.timeline").isArray());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newAssigneeId").value(responder.userId().toString()));

        // Evidence remains preserved even after source log rows are deleted by retention cleanup
        jdbcTemplate.update("DELETE FROM log_events WHERE project_id = ?", projectId);
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isNotEmpty());

        // Cross-project assignment rejection (outsider is not a member of projectId)
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/assign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeUserId\":\"" + outsider.userId() + "\",\"reason\":\"Cross-project\"}"))
                .andExpect(status().isBadRequest());

        // Invalid state transition (OPEN -> mitigate) returns 409; PATCH with status returns 400
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/mitigate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"Invalid skip\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/incidents/" + autoIncidentId + "/timeline")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").isNumber());

        // 5. Manual incident + merge
        MvcResult manualRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .header("Idempotency-Key", "manual-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\":\"" + serviceId + "\",\"title\":\"Duplicate timeout alert\",\"severity\":\"MEDIUM\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        UUID manualId = UUID.fromString(objectMapper.readTree(manualRes.getResponse().getContentAsString()).get("id").asText());

        // Repeat manual submission with same Idempotency-Key returns same incident ID
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .header("Idempotency-Key", "manual-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\":\"" + serviceId + "\",\"title\":\"Duplicate timeout alert\",\"severity\":\"MEDIUM\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(manualId.toString()));

        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/incidents/" + manualId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated duplicate alert\",\"expectedVersion\":0}"))
                .andExpect(status().isOk());

        // Stale expectedVersion returns 409 Conflict
        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/incidents/" + manualId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Stale update\",\"expectedVersion\":0}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/incidents/" + manualId + "/merge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetIncidentId\":\"" + autoIncidentId + "\",\"reason\":\"Duplicate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MERGED"));
    }

    private long count(String sql, Object... args) {
        Long cnt = jdbcTemplate.queryForObject(sql, Long.class, args);
        return cnt != null ? cnt : 0L;
    }

    private void awaitCondition(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(150);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private UserSession registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Test","lastName":"User","email":"%s","password":"Str0ngPassword!1"}
                                """.formatted(email)))
                .andExpect(status().isCreated());
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Str0ngPassword!1"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return new UserSession(UUID.fromString(json.get("userId").asText()), json.get("accessToken").asText());
    }

    private UUID createProject(String jwt, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"desc\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createService(String jwt, UUID projectId, String name, String env) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"environment\":\"" + env + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private void addMember(String jwt, UUID projectId, UUID userId, String role) throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated());
    }

    private String createCredential(String jwt, UUID projectId, UUID serviceId, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("apiKey").asText();
    }

    private record UserSession(UUID userId, String jwt) {
    }
}
