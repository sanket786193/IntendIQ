package com.incidentiq.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.messaging.application.handler.EventHandler;
import com.incidentiq.messaging.application.handler.EventHandlerRegistry;
import com.incidentiq.messaging.application.handler.LogIngestedEventHandler;
import com.incidentiq.messaging.application.port.out.ProcessedLogProjectionRepositoryPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import com.incidentiq.messaging.domain.service.BackoffCalculator;
import com.incidentiq.messaging.domain.service.ErrorMessageSanitizer;
import com.incidentiq.messaging.domain.service.PartitionKeyGenerator;
import com.incidentiq.messaging.infrastructure.kafka.serializer.JacksonEventEnvelopeCodec;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import tools.jackson.databind.ObjectMapper;

class MessagingDomainAndCodecTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JacksonEventEnvelopeCodec codec = new JacksonEventEnvelopeCodec(objectMapper);
    private final EventEnvelopeValidator validator = new EventEnvelopeValidator();

    @Test
    void buildsAndSerializesBoundedEnvelopeWithoutPolymorphicMetadata() {
        UUID eventId = UUID.randomUUID();
        UUID logId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-04T10:00:00Z");

        String longMsg = "x".repeat(3000);
        LogIngestedPayload payload = new LogIngestedPayload(
                logId, "client-evt-1", "ERROR", longMsg, "java.sql.SQLTimeoutException", now
        );
        assertThat(payload.message()).hasSize(EventEnvelope.MAX_BOUNDED_MESSAGE_LENGTH);

        EventEnvelope<LogIngestedPayload> envelope = new EventEnvelope<>(
                eventId, "LOG_INGESTED", 1, "incidentiq.ingestion", "LOG_EVENT",
                logId, projectId, serviceId, "PRODUCTION", now, null, "corr-1", null, "trace-1", payload
        );
        validator.validateEnvelope(envelope);

        String json = codec.serialize(envelope);
        assertThat(json)
                .doesNotContain("@class")
                .doesNotContain("__TypeId__")
                .contains("\"eventType\":\"LOG_INGESTED\"");

        String stamped = codec.serializeWithPublishedAt(json, now.plusSeconds(1));
        EventEnvelope<LogIngestedPayload> decoded = codec.deserializeLogIngested(stamped);
        assertThat(decoded.eventId()).isEqualTo(eventId);
        assertThat(decoded.publishedAt()).isEqualTo(now.plusSeconds(1));
        assertThat(decoded.payload().logId()).isEqualTo(logId);
        assertThat(codec.peekHeader(stamped).traceId()).isEqualTo("trace-1");

        assertThat(PartitionKeyGenerator.forService(projectId, serviceId))
                .isEqualTo(projectId + ":" + serviceId);
    }

    @Test
    void rejectsInvalidEnvelopesUnsupportedSchemasAndMalformedJson() {
        UUID logId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-04T10:00:00Z");

        LogIngestedPayload payload = new LogIngestedPayload(logId, "evt-1", "ERROR", "Failure", null, now);
        EventEnvelope<LogIngestedPayload> wrongVersion = new EventEnvelope<>(
                UUID.randomUUID(), "LOG_INGESTED", 99, "incidentiq.ingestion", "LOG_EVENT",
                logId, projectId, serviceId, "PRODUCTION", now, null, null, null, null, payload
        );
        assertThatThrownBy(() -> validator.validateEnvelope(wrongVersion))
                .isInstanceOf(UnsupportedEventSchemaException.class);

        EventEnvelope<LogIngestedPayload> wrongAggregate = new EventEnvelope<>(
                UUID.randomUUID(), "LOG_INGESTED", 1, "incidentiq.ingestion", "LOG_EVENT",
                UUID.randomUUID(), projectId, serviceId, "PRODUCTION", now, null, null, null, null, payload
        );
        assertThatThrownBy(() -> validator.validateEnvelope(wrongAggregate))
                .isInstanceOf(InvalidEventEnvelopeException.class);

        assertThatThrownBy(() -> validator.validateRawSize("{\"a\":1}", 4))
                .isInstanceOf(InvalidEventEnvelopeException.class);
        assertThatThrownBy(() -> codec.peekHeader("{not-valid-json"))
                .isInstanceOf(InvalidEventEnvelopeException.class);
        assertThatThrownBy(() -> codec.deserializeLogIngested("{\"eventType\":\"LOG_INGESTED\"}"))
                .isInstanceOf(InvalidEventEnvelopeException.class);
    }

    @Test
    void enforcesOutboxStateTransitionsExponentialBackoffAndErrorSanitization() {
        assertThat(OutboxStatus.PENDING.canTransitionTo(OutboxStatus.PROCESSING)).isTrue();
        assertThat(OutboxStatus.PROCESSING.canTransitionTo(OutboxStatus.PUBLISHED)).isTrue();
        assertThat(OutboxStatus.PROCESSING.canTransitionTo(OutboxStatus.PENDING)).isTrue();
        assertThat(OutboxStatus.PROCESSING.canTransitionTo(OutboxStatus.FAILED)).isTrue();
        assertThat(OutboxStatus.FAILED.canTransitionTo(OutboxStatus.PENDING)).isTrue();
        assertThat(OutboxStatus.PUBLISHED.canTransitionTo(OutboxStatus.PENDING)).isFalse();

        Duration d1 = BackoffCalculator.exponentialWithJitter(1, Duration.ofSeconds(1), Duration.ofMinutes(5), 0.5);
        Duration d2 = BackoffCalculator.exponentialWithJitter(2, Duration.ofSeconds(1), Duration.ofMinutes(5), 0.5);
        Duration capped = BackoffCalculator.exponentialWithJitter(15, Duration.ofSeconds(1), Duration.ofMinutes(5), 1.0);
        assertThat(d1).isEqualTo(Duration.ofSeconds(1));
        assertThat(d2).isEqualTo(Duration.ofSeconds(2));
        assertThat(capped).isLessThanOrEqualTo(Duration.ofMinutes(5));

        String sanitized = ErrorMessageSanitizer.sanitize(
                new RuntimeException("Failed connecting to postgres://app:mySecretPass@db:5432/app token=abc123\nstackline")
        );
        assertThat(sanitized)
                .doesNotContain("mySecretPass")
                .doesNotContain("abc123")
                .doesNotContain("\n")
                .contains("[REDACTED]");
    }

    @Test
    void eventHandlerRegistryResolvesSupportedSchemaAndRejectsAmbiguityOrUnknown() {
        ProcessedLogProjectionRepositoryPort repo = Mockito.mock(ProcessedLogProjectionRepositoryPort.class);
        LogIngestedEventHandler handler = new LogIngestedEventHandler(repo);
        EventHandlerRegistry registry = new EventHandlerRegistry(List.of(handler));

        assertThat(registry.resolve("LOG_INGESTED", 1)).isSameAs(handler);
        assertThatThrownBy(() -> registry.resolve("UNKNOWN_EVENT", 1))
                .isInstanceOf(UnsupportedEventSchemaException.class);

        EventHandler<LogIngestedPayload> duplicate = new LogIngestedEventHandler(repo);
        EventHandlerRegistry ambiguous = new EventHandlerRegistry(List.of(handler, duplicate));
        assertThatThrownBy(() -> ambiguous.resolve("LOG_INGESTED", 1))
                .isInstanceOf(IllegalStateException.class);
    }
}
