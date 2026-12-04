package com.incidentiq.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;
import com.incidentiq.ingestion.domain.exception.InvalidLogLevelException;
import com.incidentiq.ingestion.domain.exception.InvalidLogTimestampException;
import com.incidentiq.ingestion.domain.exception.InvalidTraceContextException;
import com.incidentiq.ingestion.domain.model.LogEvent;
import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.LogEventFactory;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer;
import com.incidentiq.ingestion.domain.service.sanitization.LogContentFingerprinter;
import com.incidentiq.ingestion.domain.service.sanitization.LogSanitizationPolicy;
import com.incidentiq.ingestion.domain.service.sanitization.LogSanitizer;
import com.incidentiq.ingestion.domain.service.validation.LogValidationChain;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LogValidationNormalizationSanitizationTest {

    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    private final LogEventFactory factory = new LogEventFactory(
            LogValidationChain.defaultChain(),
            new LogNormalizer(),
            new LogSanitizer(new LogSanitizationPolicy(Set.of("merchant_secret"))),
            new LogContentFingerprinter()
    );
    private final IngestionValidationLimits limits = IngestionValidationLimits.defaults();

    @Test
    void createsNormalizedLogAndMapsWarningAliasAndStripsReservedAttributes() {
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("projectId", "spoofed-project");
        attrs.put("serviceId", "spoofed-service");
        attrs.put("environment", "DEV");
        attrs.put("httpStatus", 504);

        RawLogInput raw = new RawLogInput(
                "evt-1001",
                " warning ",
                "  Upstream gateway timed out  ",
                "com.example.GatewayClient",
                "http-nio-8080-exec-1",
                "4BF92F3577B34DA6A3CE929D0E0E4736",
                "00F067AA0BA902B7",
                "corr-abc-123",
                "java.util.concurrent.TimeoutException",
                "TimeoutException at line 42",
                "1.4.2",
                "2026-12-01T11:59:30Z",
                attrs
        );

        LogEvent event = factory.create(raw, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW);

        assertThat(event.projectId()).isEqualTo(PROJECT_ID);
        assertThat(event.serviceId()).isEqualTo(SERVICE_ID);
        assertThat(event.environment()).isEqualTo("PROD");
        assertThat(event.level()).isEqualTo(LogLevel.WARN);
        assertThat(event.message()).isEqualTo("Upstream gateway timed out");
        assertThat(event.traceId().value()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(event.spanId().value()).isEqualTo("00f067aa0ba902b7");
        assertThat(event.attributes().values())
                .containsOnlyKeys("httpStatus")
                .containsEntry("httpStatus", 504);
        assertThat(event.contentFingerprint()).hasSize(64);
    }

    @Test
    void rejectsInvalidLogLevelsBlankMessagesAndInvalidEventIds() {
        RawLogInput badLevel = validRaw("evt-bad-level", "CRITICAL", "Valid message", NOW.toString());
        assertThatThrownBy(() -> factory.create(badLevel, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogLevelException.class);

        RawLogInput blankMsg = validRaw("evt-blank-msg", "ERROR", "   ", NOW.toString());
        assertThatThrownBy(() -> factory.create(blankMsg, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogEventException.class);

        RawLogInput blankEventId = validRaw("   ", "ERROR", "Failure", NOW.toString());
        assertThatThrownBy(() -> factory.create(blankEventId, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogEventException.class);

        RawLogInput longEventId = validRaw("e".repeat(129), "ERROR", "Failure", NOW.toString());
        assertThatThrownBy(() -> factory.create(longEventId, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogEventException.class);
    }

    @Test
    void rejectsFutureAndTooOldTimestampsAndMalformedTraceIds() {
        RawLogInput tooFuture = validRaw(
                "evt-future", "ERROR", "Clock skewed", NOW.plus(Duration.ofMinutes(10)).toString()
        );
        assertThatThrownBy(() -> factory.create(tooFuture, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogTimestampException.class);

        RawLogInput tooOld = validRaw(
                "evt-old", "ERROR", "Stale log", NOW.minus(Duration.ofDays(120)).toString()
        );
        assertThatThrownBy(() -> factory.create(tooOld, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogTimestampException.class);

        RawLogInput badTrace = new RawLogInput(
                "evt-bad-trace", "ERROR", "Bad trace", null, null,
                "not-a-valid-32-hex-trace-id", null, null, null, null, null, NOW.toString(), Map.of()
        );
        assertThatThrownBy(() -> factory.create(badTrace, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidTraceContextException.class);
    }

    @Test
    void enforcesAttributeDepthCountAndFiniteNumberConstraints() {
        Map<String, Object> deep = Map.of("a", Map.of("b", Map.of("c", Map.of("d", Map.of("e", Map.of("f", "too-deep"))))));
        RawLogInput deepRaw = new RawLogInput(
                "evt-deep", "INFO", "Deep attr", null, null, null, null, null, null, null, null, NOW.toString(), deep
        );
        assertThatThrownBy(() -> factory.create(deepRaw, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogEventException.class);

        RawLogInput nanRaw = new RawLogInput(
                "evt-nan", "INFO", "NaN attr", null, null, null, null, null, null, null, null, NOW.toString(),
                Map.of("latencyMs", Double.NaN)
        );
        assertThatThrownBy(() -> factory.create(nanRaw, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW))
                .isInstanceOf(InvalidLogEventException.class);

        IngestionValidationLimits tinyLimit = new IngestionValidationLimits(
                8192, 32768, 16384, 2, 5, Duration.ofMinutes(5), Duration.ofDays(90)
        );
        RawLogInput tooMany = new RawLogInput(
                "evt-many", "INFO", "Many attrs", null, null, null, null, null, null, null, null, NOW.toString(),
                Map.of("k1", 1, "k2", 2, "k3", 3)
        );
        assertThatThrownBy(() -> factory.create(tooMany, PROJECT_ID, SERVICE_ID, "PROD", tinyLimit, NOW))
                .isInstanceOf(InvalidLogEventException.class);
    }

    @Test
    void sanitizesSecretsTokensCardsAndNestedAttributesSafely() {
        String fakeJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
        String fakeApiKey = "iiq_prod_abcd1234ef56.0123456789abcdef0123456789abcdef";

        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("password", "super-secret-value");
        attrs.put("merchant_secret", "custom-key-secret");
        attrs.put("nested", Map.of("api_key", "should-be-masked", "safe", "ok"));
        attrs.put("headers", List.of("Authorization=Bearer topsecrettoken1234"));

        RawLogInput raw = new RawLogInput(
                "evt-sanitize-1",
                "ERROR",
                "Failed auth password=myPass123 Bearer " + fakeJwt + " uri=postgres://appuser:dbpass99@db.internal:5432/app key=" + fakeApiKey + " card=4111-1111-1111-1111 order=1234567890123",
                null,
                null,
                null,
                null,
                null,
                "SecurityException",
                "Caused by cookie=session_abc123; -----BEGIN PRIVATE KEY-----\nMIIBVQIBADAN\n-----END PRIVATE KEY-----",
                "2.0.0",
                NOW.toString(),
                attrs
        );

        LogEvent event = factory.create(raw, PROJECT_ID, SERVICE_ID, "PROD", limits, NOW);

        assertThat(event.message())
                .doesNotContain("myPass123")
                .doesNotContain(fakeJwt)
                .doesNotContain("dbpass99")
                .doesNotContain(fakeApiKey)
                .doesNotContain("4111-1111-1111-1111")
                .contains("password=[REDACTED]")
                .contains("postgres://appuser:[REDACTED]@db.internal:5432/app")
                .contains("1234567890123"); // Not Luhn-valid order id preserved

        assertThat(event.stackTrace())
                .doesNotContain("session_abc123")
                .doesNotContain("MIIBVQIBADAN")
                .contains("[REDACTED]");

        assertThat(event.attributes().values())
                .containsEntry("password", "[REDACTED]")
                .containsEntry("merchant_secret", "[REDACTED]");

        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) event.attributes().values().get("nested");
        assertThat(nested).containsEntry("api_key", "[REDACTED]").containsEntry("safe", "ok");

        @SuppressWarnings("unchecked")
        List<Object> headers = (List<Object>) event.attributes().values().get("headers");
        assertThat(headers.getFirst().toString()).doesNotContain("topsecrettoken1234").contains("[REDACTED]");
    }

    @Test
    void computesDeterministicFingerprintIndependentOfAttributeKeyOrder() {
        Map<String, Object> attrs1 = new LinkedHashMap<>();
        attrs1.put("a", 1);
        attrs1.put("b", "two");

        Map<String, Object> attrs2 = new LinkedHashMap<>();
        attrs2.put("b", "two");
        attrs2.put("a", 1);

        LogEvent first = factory.create(
                new RawLogInput("evt-fp-1", "INFO", "Order created", null, null, null, null, null, null, null, "1.0.0", NOW.toString(), attrs1),
                PROJECT_ID, SERVICE_ID, "PROD", limits, NOW
        );
        LogEvent second = factory.create(
                new RawLogInput("evt-fp-1", "INFO", "Order created", null, null, null, null, null, null, null, "1.0.0", NOW.toString(), attrs2),
                PROJECT_ID, SERVICE_ID, "PROD", limits, NOW.plusSeconds(30)
        );
        LogEvent modified = factory.create(
                new RawLogInput("evt-fp-1", "INFO", "Order updated", null, null, null, null, null, null, null, "1.0.0", NOW.toString(), attrs2),
                PROJECT_ID, SERVICE_ID, "PROD", limits, NOW
        );

        assertThat(first.contentFingerprint()).isEqualTo(second.contentFingerprint());
        assertThat(first.contentFingerprint()).isNotEqualTo(modified.contentFingerprint());
    }

    private RawLogInput validRaw(String eventId, String level, String message, String occurredAt) {
        return new RawLogInput(
                eventId, level, message, null, null, null, null, null, null, null, null, occurredAt, Map.of()
        );
    }
}
