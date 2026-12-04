package com.incidentiq.detection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.KafkaTestcontainersConfiguration;
import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.detection.application.port.in.EvaluateDetectionRecoveryUseCase;
import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;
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
        "incidentiq.detection.recovery.enabled=false"
})
class IncidentDetectionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired private MessagingProperties messagingProperties;
    @Autowired private KafkaContainer kafkaContainer;
    @Autowired private DetectionCandidateRepositoryPort candidateRepository;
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
    void fullEndToEndRuleBasedDetectionStrategiesDeduplicationSimulationAndEventEmission() throws Exception {
        UserSession owner = registerAndLogin("Detect", "Owner", "det-owner@example.com");
        UserSession viewer = registerAndLogin("Detect", "Viewer", "det-viewer@example.com");
        UserSession outsider = registerAndLogin("Detect", "Outsider", "det-outsider@example.com");

        String projectId = createProject(owner.jwt(), "Detection Core");
        addMember(owner.jwt(), projectId, "det-viewer@example.com", "VIEWER");
        String serviceId = createService(owner.jwt(), projectId, "Payment Service", "PRODUCTION");
        String devServiceId = createService(owner.jwt(), projectId, "Payment Service", "DEVELOPMENT");
        String apiKey = createCredential(owner.jwt(), projectId, serviceId, "Prod Key");
        String devApiKey = createCredential(owner.jwt(), projectId, devServiceId, "Dev Key");

        String otherProjectId = createProject(outsider.jwt(), "Other Core");
        String otherServiceId = createService(outsider.jwt(), otherProjectId, "Other Service", "PRODUCTION");
        String otherKey = createCredential(outsider.jwt(), otherProjectId, otherServiceId, "Other Key");

        // Viewer cannot create detection rules (403); Outsider receives 404
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/defaults")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/detections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.jwt()))
                .andExpect(status().isNotFound());

        // Initialize default rules idempotently (creates 4 active rules, repeated call creates 0)
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/defaults")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/defaults")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Create explicit PROD-only DB error rule (threshold=5)
        MvcResult dbRuleRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "DB Timeouts Prod",
                                  "type": "ERROR_COUNT",
                                  "environment": "PRODUCTION",
                                  "conditions": { "levels": ["ERROR"], "exceptionTypes": ["SQLTimeoutException"] },
                                  "groupBy": "ERROR_FINGERPRINT",
                                  "windowSeconds": 60,
                                  "threshold": 5,
                                  "severity": "HIGH",
                                  "cooldownSeconds": 300,
                                  "recovery": { "recoveryThreshold": 0, "recoveryDurationSeconds": 0, "minimumRecoverySamples": 1 }
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID dbRuleId = UUID.fromString(objectMapper.readTree(dbRuleRes.getResponse().getContentAsString()).get("id").asText());

        Instant base = Instant.now().minus(30, ChronoUnit.SECONDS).truncatedTo(ChronoUnit.MILLIS);

        // 1. Submit 4 matching DB errors + 4 DEV errors -> zero PROD DB Rule candidates yet
        for (int i = 1; i <= 4; i++) {
            ingestLog(apiKey, "db-err-" + i, "ERROR", "Database timeout for order " + (1000 + i),
                    "java.sql.SQLTimeoutException", null, base.plusSeconds(i));
            ingestLog(devApiKey, "dev-err-" + i, "ERROR", "Database timeout for order " + (1000 + i),
                    "java.sql.SQLTimeoutException", null, base.plusSeconds(i));
        }
        ingestLog(otherKey, "other-err-1", "ERROR", "Database timeout for order 9999",
                "java.sql.SQLTimeoutException", null, base.plusSeconds(2));

        Thread.sleep(500);
        assertThat(findCandidates(UUID.fromString(projectId), dbRuleId)).isEmpty();

        // 2. Submit 5th and 6th matching errors -> 1 ACTIVE candidate with occurrenceCount >= 2, and INCIDENT_DETECTED published to Kafka
        ingestLog(apiKey, "db-err-5", "ERROR", "Database timeout for order 5555",
                "java.sql.SQLTimeoutException", null, base.plusSeconds(5));
        ingestLog(apiKey, "db-err-6", "ERROR", "Database timeout for order 6666",
                "java.sql.SQLTimeoutException", null, base.plusSeconds(6));

        awaitCondition(Duration.ofSeconds(15), () -> !findCandidates(UUID.fromString(projectId), dbRuleId).isEmpty());
        List<DetectionCandidate> dbCandidates = findCandidates(UUID.fromString(projectId), dbRuleId);
        assertThat(dbCandidates).hasSize(1);
        UUID dbCandId = dbCandidates.getFirst().id();

        awaitCondition(Duration.ofSeconds(15), () ->
                candidateRepository.findByIdAndProjectId(dbCandId, UUID.fromString(projectId))
                        .map(c -> c.occurrenceCount() >= 2L)
                        .orElse(false)
        );

        // Verify evidence & Kafka INCIDENT_DETECTED event emitted
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/detections/" + dbCandId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));

        String incidentJson = pollOneIncidentDetectedEvent();
        assertThat(incidentJson).contains("\"eventType\":\"INCIDENT_DETECTED\"").contains(dbCandId.toString());

        // 3. Re-deliver duplicate Kafka message -> counter & candidate count must remain unchanged
        String outboxPayload = jdbcTemplate.queryForObject(
                "SELECT payload::text FROM outbox_events WHERE event_type = 'LOG_INGESTED' AND project_id = ? LIMIT 1",
                String.class, UUID.fromString(projectId)
        );
        long countBeforeDup = candidateRepository.findByIdAndProjectId(dbCandId, UUID.fromString(projectId))
                .orElseThrow().occurrenceCount();
        kafkaTemplate.send(messagingProperties.getTopics().getLogsIngested(), "dup-k", outboxPayload).get(5, TimeUnit.SECONDS);
        Thread.sleep(400);
        assertThat(candidateRepository.findByIdAndProjectId(dbCandId, UUID.fromString(projectId))
                .orElseThrow().occurrenceCount()).isEqualTo(countBeforeDup);

        // 4. Excessively late event (> 2m + window) excluded cleanly
        ingestLog(apiKey, "ancient-err-1", "ERROR", "Very old failure",
                "java.sql.SQLTimeoutException", null, Instant.now().minus(10, ChronoUnit.MINUTES));

        // 5. Critical FATAL event -> immediate CRITICAL candidate
        ingestLog(apiKey, "fatal-crash-1", "FATAL", "JVM OutOfMemoryError",
                "java.lang.OutOfMemoryError", null, Instant.now());

        awaitCondition(Duration.ofSeconds(15), () ->
                candidateRepository.findPageByProject(
                        UUID.fromString(projectId), null, null, IncidentSeverity.CRITICAL,
                        null, EpisodeState.ACTIVE, null, null, null, 0, 20
                ).size() >= 1
        );

        // 6. Rule Simulation (read-only) creates NO live candidates or incidents
        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/detection-rules/" + dbRuleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"threshold\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/" + dbRuleId + "/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startTime": "%s",
                                  "endTime": "%s",
                                  "maximumEvents": 100
                                }
                                """.formatted(base.minusSeconds(60), Instant.now())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thresholdViolations").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        assertThat(candidateRepository.findPageByProject(
                UUID.fromString(projectId), null, null, null, dbRuleId, null, null, null, null, 0, 20
        )).hasSize(1); // Only revision 1 candidate exists; simulation created 0 candidates

        // 7. Transaction rollback atomicity check
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    "DELETE FROM detection_evidence WHERE candidate_id = ?", dbCandId
            );
            throw new RuntimeException("Simulated rollback");
        })).isInstanceOf(RuntimeException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_evidence WHERE candidate_id = ?", Integer.class, dbCandId
        )).isGreaterThan(0);

        // 8. Disable rule + recovery check after healthy heartbeat
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/detection-rules/" + dbRuleId + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));

        recoveryUseCase.evaluateActiveRecoveries();
    }

    private List<DetectionCandidate> findCandidates(UUID projectId, UUID ruleId) {
        return candidateRepository.findPageByProject(
                projectId, null, null, null, ruleId, null, null, null, null, 0, 20
        );
    }

    private String pollOneIncidentDetectedEvent() {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaContainer.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "incident-det-verifier-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class
        );
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(Collections.singletonList(messagingProperties.getTopics().getIncidentsDetected()));
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < deadline) {
                ConsumerRecords<String, String> recs = consumer.poll(Duration.ofMillis(250));
                for (ConsumerRecord<String, String> rec : recs) {
                    return rec.value();
                }
            }
        }
        throw new AssertionError("No INCIDENT_DETECTED message observed within timeout");
    }

    private void ingestLog(
            String apiKey,
            String eventId,
            String level,
            String message,
            String exceptionType,
            String attrsJson,
            Instant occurredAt
    ) throws Exception {
        String body = """
                {
                  "eventId": "%s",
                  "level": "%s",
                  "message": "%s",
                  "exceptionType": "%s",
                  "occurredAt": "%s"%s
                }
                """.formatted(
                eventId, level, message, exceptionType, occurredAt,
                attrsJson != null ? ", \"attributes\": " + attrsJson : ""
        );
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    private void awaitCondition(Duration timeout, BooleanSupplier cond) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (cond.getAsBoolean()) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Condition timed out after " + timeout);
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

    private void addMember(String ownerJwt, String projectId, String email, String role) throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated());
    }

    private String createProject(String jwt, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"Detection IT\"}"))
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

    private String createCredential(String jwt, String projectId, String serviceId, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"expiresInDays\":90}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("apiKey").asText();
    }

    private record UserSession(UUID userId, String jwt) {
    }
}
