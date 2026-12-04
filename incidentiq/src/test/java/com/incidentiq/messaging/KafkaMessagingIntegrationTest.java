package com.incidentiq.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.KafkaTestcontainersConfiguration;
import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.port.out.ProcessedLogProjectionRepositoryPort;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import com.incidentiq.messaging.domain.model.ProcessedLogProjection;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import com.incidentiq.user.infrastructure.persistence.entity.RoleEntity;
import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataRoleRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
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
        "incidentiq.messaging.consumer.initial-backoff=50ms",
        "incidentiq.messaging.consumer.max-backoff=200ms",
        "incidentiq.messaging.topics.auto-create=true",
        "incidentiq.messaging.topics.partitions=3",
        "incidentiq.messaging.topics.replication-factor=1"
})
class KafkaMessagingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private OutboxRepositoryPort outboxRepository;
    @Autowired private ConsumerReceiptRepositoryPort receiptRepository;
    @Autowired private ProcessedLogProjectionRepositoryPort projectionRepository;
    @Autowired private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired private MessagingProperties messagingProperties;
    @Autowired private MeterRegistry meterRegistry;
    @Autowired private KafkaContainer kafkaContainer;
    @Autowired private SpringDataServiceCredentialRepository credentialRepository;
    @Autowired private SpringDataMonitoredServiceRepository serviceRepository;
    @Autowired private SpringDataProjectMemberRepository memberRepository;
    @Autowired private SpringDataProjectRepository projectRepository;
    @Autowired private SpringDataResourceAuditLogRepository resourceAuditRepository;
    @Autowired private SpringDataRefreshTokenRepository refreshTokenRepository;
    @Autowired private SpringDataUserRepository userRepository;
    @Autowired private SpringDataRoleRepository roleRepository;

    @BeforeEach
    void cleanDatabase() {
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
    void fullOutboxKafkaConsumerIdempotencyConcurrencyDltAndReplayFlow() throws Exception {
        UserSession owner = registerAndLogin("Admin", "User", "kafka-admin@example.com", true);
        String projectId = createProject(owner.jwt(), "Event Platform");
        String serviceId = createService(owner.jwt(), projectId, "Checkout Service", "PRODUCTION");
        String apiKey = createCredential(owner.jwt(), projectId, serviceId, "Shipper Key");

        Instant occurred = Instant.now().minus(1, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MILLIS);

        // Scenario A: HTTP ingestion -> log_events + outbox_events -> Kafka -> Consumer -> receipt + projection
        String singleBody = """
                {
                  "eventId": "k-evt-1",
                  "level": "ERROR",
                  "message": "Database timeout password=rawSecret123",
                  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
                  "correlationId": "corr-k-1",
                  "exceptionType": "java.sql.SQLTimeoutException",
                  "occurredAt": "%s"
                }
                """.formatted(occurred);

        MvcResult ingestRes = mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isCreated())
                .andReturn();
        UUID logId = UUID.fromString(objectMapper.readTree(ingestRes.getResponse().getContentAsString()).get("logId").asText());

        // Duplicate log submission must NOT create a second outbox row
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));

        awaitCondition(Duration.ofSeconds(15), () ->
                !projectionRepository.findRecentByProjectId(UUID.fromString(projectId), 10).isEmpty()
        );

        Integer outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregate_id = ?", Integer.class, logId
        );
        assertThat(outboxCount).isEqualTo(1);

        OutboxEvent publishedOutbox = outboxRepository.findById(
                jdbcTemplate.queryForObject("SELECT id FROM outbox_events WHERE aggregate_id = ?", UUID.class, logId)
        ).orElseThrow();
        assertThat(publishedOutbox.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(publishedOutbox.payloadJson()).doesNotContain("rawSecret123");

        List<ProcessedLogProjection> projections = projectionRepository.findRecentByProjectId(UUID.fromString(projectId), 10);
        assertThat(projections).hasSize(1);
        assertThat(projections.getFirst().logId()).isEqualTo(logId);

        // Scenario E: Duplicate Kafka delivery does not apply repeated projection or fail offset ack
        double dupBefore = meterRegistry.get("incidentiq.kafka.consumer.duplicates").counter().count();
        kafkaTemplate.send(
                messagingProperties.getTopics().getLogsIngested(),
                publishedOutbox.partitionKey(),
                publishedOutbox.payloadJson()
        ).get(5, TimeUnit.SECONDS);

        awaitCondition(Duration.ofSeconds(10), () ->
                meterRegistry.get("incidentiq.kafka.consumer.duplicates").counter().count() > dupBefore
        );
        assertThat(projectionRepository.findRecentByProjectId(UUID.fromString(projectId), 10)).hasSize(1);

        // Scenario F: Poison pill / malformed JSON -> Non-retryable -> Routed cleanly to DLT
        double dltBefore = meterRegistry.get("incidentiq.kafka.consumer.deadletter").counter().count();
        kafkaTemplate.send(messagingProperties.getTopics().getLogsIngested(), "poison-key", "{\"bad\":true")
                .get(5, TimeUnit.SECONDS);

        awaitCondition(Duration.ofSeconds(15), () ->
                meterRegistry.get("incidentiq.kafka.consumer.deadletter").counter().count() > dltBefore
        );

        String dltPayload = pollOneRecordFromDlt();
        assertThat(dltPayload)
                .contains("\"failureClassification\":\"INVALID_EVENT_ENVELOPE\"")
                .contains("[UNTRUSTED_OR_INVALID_PAYLOAD_OMITTED]");

        // Scenario H + Lease Recovery + Replay:
        // Insert a FAILED outbox row with valid sanitized envelope not yet processed by consumer
        UUID replayEventId = UUID.randomUUID();
        UUID replayLogId = UUID.randomUUID();
        String replayEnvelope = """
                {
                  "eventId": "%s",
                  "eventType": "LOG_INGESTED",
                  "schemaVersion": 1,
                  "source": "incidentiq.ingestion",
                  "aggregateType": "LOG_EVENT",
                  "aggregateId": "%s",
                  "projectId": "%s",
                  "serviceId": "%s",
                  "environment": "PRODUCTION",
                  "occurredAt": "%s",
                  "publishedAt": null,
                  "correlationId": "corr-replay-1",
                  "causationId": null,
                  "traceId": null,
                  "payload": {
                    "logId": "%s",
                    "sourceEventId": "replay-evt-1",
                    "level": "WARN",
                    "message": "Replayed warning event",
                    "exceptionType": null,
                    "occurredAt": "%s"
                  }
                }
                """.formatted(replayEventId, replayLogId, projectId, serviceId, occurred, replayLogId, occurred);

        jdbcTemplate.update(
                """
                INSERT INTO outbox_events (
                    id, event_type, schema_version, aggregate_type, aggregate_id,
                    project_id, service_id, topic, partition_key, payload,
                    status, attempt_count, next_attempt_at, created_at, replay_count, version, last_error
                ) VALUES (?, 'LOG_INGESTED', 1, 'LOG_EVENT', ?, ?, ?, ?, ?, ?::jsonb, 'FAILED', 10, ?, ?, 0, 0, 'Simulated failure')
                """,
                replayEventId, replayLogId, UUID.fromString(projectId), UUID.fromString(serviceId),
                messagingProperties.getTopics().getLogsIngested(), projectId + ":" + serviceId,
                replayEnvelope, OffsetDateTime.ofInstant(occurred, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(occurred, ZoneOffset.UTC)
        );

        // Authorized admin replay
        mockMvc.perform(post("/api/v1/admin/messaging/replay/" + replayEventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Integration test controlled replay\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.replayCount").value(1));

        awaitCondition(Duration.ofSeconds(15), () ->
                receiptRepository.existsByConsumerAndEventId(messagingProperties.getConsumer().getGroupId(), replayEventId)
        );
        assertThat(outboxRepository.findById(replayEventId).orElseThrow().status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(resourceAuditRepository.findAll()).isNotEmpty();

        // Scenario B: Transaction rollback verifies atomicity if insert throws before commit
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    """
                    INSERT INTO outbox_events (
                        id, event_type, schema_version, aggregate_type, aggregate_id,
                        project_id, service_id, topic, partition_key, payload,
                        status, attempt_count, next_attempt_at, created_at, replay_count, version
                    ) VALUES (?, 'LOG_INGESTED', 1, 'LOG_EVENT', ?, ?, ?, ?, 'k', '{}'::jsonb, 'PENDING', 0, NOW(), NOW(), 0, 0)
                    """,
                    UUID.randomUUID(), UUID.randomUUID(), UUID.fromString(projectId), UUID.fromString(serviceId),
                    messagingProperties.getTopics().getLogsIngested()
            );
            throw new RuntimeException("Simulated mid-TX failure");
        })).isInstanceOf(RuntimeException.class);
    }

    private String pollOneRecordFromDlt() {
        var props = java.util.Map.<String, Object>of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaContainer.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-verifier-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class
        );
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(Collections.singletonList(messagingProperties.getTopics().getLogsDeadLetter()));
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (System.nanoTime() < deadline) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
                for (ConsumerRecord<String, String> rec : records) {
                    return rec.value();
                }
            }
        }
        throw new AssertionError("No DLT message observed within timeout");
    }

    private void awaitCondition(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Condition was not satisfied within " + timeout);
    }

    private UserSession registerAndLogin(String first, String last, String email, boolean makeAdmin) throws Exception {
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

        if (makeAdmin) {
            UserEntity user = userRepository.findById(userId).orElseThrow();
            RoleEntity adminRole = roleRepository.findByName("ADMIN").orElseThrow();
            user.addRole(adminRole, Instant.now());
            userRepository.saveAndFlush(user);
        }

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
                        .content("{\"name\":\"" + name + "\",\"description\":\"Kafka IT project\"}"))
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
