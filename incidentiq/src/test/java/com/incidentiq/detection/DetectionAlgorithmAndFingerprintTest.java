package com.incidentiq.detection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.detection.application.registry.DetectionStrategyRegistry;
import com.incidentiq.detection.domain.algorithm.ErrorFingerprintGenerator;
import com.incidentiq.detection.domain.algorithm.SeverityClassifier;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator.BoundedWindowBuffer;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator.BoundedWindowBuffer.WindowObservation;
import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import com.incidentiq.detection.domain.exception.InvalidDetectionThresholdException;
import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import com.incidentiq.detection.domain.service.ObservationClassifier;
import com.incidentiq.detection.domain.service.ObservationClassifier.ObservationKind;
import com.incidentiq.detection.domain.strategy.CriticalEventStrategy;
import com.incidentiq.detection.domain.strategy.ErrorCountStrategy;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DetectionAlgorithmAndFingerprintTest {

    private static final Instant T0 = Instant.parse("2026-12-04T10:00:00Z");
    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private final DetectionStrategyRegistry registry = new DetectionStrategyRegistry();
    private final ErrorFingerprintGenerator fingerprinter = new ErrorFingerprintGenerator();

    @Test
    void slidingWindowEnforcesHalfOpenBoundariesExpirationAndRequestDeduplication() {
        BoundedWindowBuffer buffer = new BoundedWindowBuffer(60, 20);
        // At exactly T0+0s -> excluded from (T0, T0+60s] when evaluated at T0+60s
        buffer.record(WindowObservation.of("log:0", UUID.randomUUID(), "e0", "ERROR_MATCH", "err", T0, true, true, false, null));
        buffer.record(WindowObservation.of("log:1", UUID.randomUUID(), "e1", "ERROR_MATCH", "err", T0.plusSeconds(10), true, true, false, null));
        // Duplicate request dedupKey must NOT double count
        buffer.record(WindowObservation.of("req:100", UUID.randomUUID(), "e2", "HTTP_REQUEST_ERROR", "err", T0.plusSeconds(20), true, true, false, null));
        buffer.record(WindowObservation.of("req:100", UUID.randomUUID(), "e3", "HTTP_REQUEST_ERROR", "err", T0.plusSeconds(21), true, true, false, null));
        buffer.record(WindowObservation.of("log:4", UUID.randomUUID(), "e4", "ERROR_MATCH", "err", T0.plusSeconds(60), true, true, false, null));

        DetectionWindow window = buffer.snapshotAt(T0.plusSeconds(60));
        assertThat(SlidingWindowAggregator.isInWindow(T0, T0, T0.plusSeconds(60))).isFalse();
        assertThat(SlidingWindowAggregator.isInWindow(T0.plusSeconds(60), T0, T0.plusSeconds(60))).isTrue();
        assertThat(window.totalSamples()).isEqualTo(3);
        assertThat(window.matchingCount()).isEqualTo(3);
    }

    @Test
    void errorCountRateLatencyAndCriticalStrategiesEvaluateAccurately() {
        DetectionRule countRule = rule(RuleType.ERROR_COUNT, ThresholdConfig.forErrorCount(5), 60, 1, IncidentSeverity.HIGH);
        DetectionResult below = registry.resolve(RuleType.ERROR_COUNT)
                .evaluate(countRule, new DetectionWindow(T0, T0.plusSeconds(60), 4, 4, 0, null, List.of()), T0.plusSeconds(60));
        DetectionResult equal = registry.resolve(RuleType.ERROR_COUNT)
                .evaluate(countRule, new DetectionWindow(T0, T0.plusSeconds(60), 5, 5, 0, null, List.of()), T0.plusSeconds(60));
        assertThat(below.triggered()).isFalse();
        assertThat(equal.triggered()).isTrue();
        assertThat(equal.severity()).isEqualTo(IncidentSeverity.HIGH);

        // ErrorRate: zero denominator & minimumSamples guard & triggered at 15%
        DetectionRule rateRule = rule(RuleType.ERROR_RATE, ThresholdConfig.forErrorRate(10.0), 300, 100, IncidentSeverity.HIGH);
        assertThat(registry.resolve(RuleType.ERROR_RATE)
                .evaluate(rateRule, new DetectionWindow(T0, T0.plusSeconds(300), 0, 0, 0, null, List.of()), T0).triggered()).isFalse();
        assertThat(registry.resolve(RuleType.ERROR_RATE)
                .evaluate(rateRule, new DetectionWindow(T0, T0.plusSeconds(300), 50, 25, 0, null, List.of()), T0).triggered()).isFalse();
        DetectionResult rateTriggered = registry.resolve(RuleType.ERROR_RATE)
                .evaluate(rateRule, new DetectionWindow(T0, T0.plusSeconds(300), 100, 15, 0, null, List.of()), T0);
        assertThat(rateTriggered.triggered()).isTrue();
        assertThat(rateTriggered.observedValue()).isEqualTo(15.0);

        // Ordinary INFO logs are ignored by ERROR_RATE and negative durations ignored by LATENCY_THRESHOLD
        DetectionEventInput plainInfo = event(UUID.randomUUID(), "INFO", "User logged in", null, null, null, null);
        assertThat(ObservationClassifier.classify(rateRule, plainInfo).kind()).isEqualTo(ObservationKind.IGNORED);

        DetectionRule latencyRule = rule(RuleType.LATENCY_THRESHOLD, ThresholdConfig.forLatency(2000L, 10), 300, 10, IncidentSeverity.MEDIUM);
        DetectionEventInput negativeLatency = event(UUID.randomUUID(), "WARN", "Bad metric", "HTTP_REQUEST_COMPLETED", "r-1", 200, -5L);
        assertThat(ObservationClassifier.classify(latencyRule, negativeLatency).kind()).isEqualTo(ObservationKind.IGNORED);
        DetectionResult latencyResult = registry.resolve(RuleType.LATENCY_THRESHOLD)
                .evaluate(latencyRule, new DetectionWindow(T0, T0.plusSeconds(300), 20, 0, 12, 3500L, List.of()), T0);
        assertThat(latencyResult.triggered()).isTrue();
        assertThat(latencyResult.observedValue()).isEqualTo(12.0);

        // Critical event triggers on 1 matching critical log, not plain ERROR
        DetectionRule critRule = new DetectionRule(
                UUID.randomUUID(), PROJECT_ID, null, "Rule-CRITICAL_EVENT", null,
                RuleType.CRITICAL_EVENT, RuleStatus.ACTIVE, "PRODUCTION", RuleCondition.empty(),
                GroupingStrategy.ERROR_FINGERPRINT, ThresholdConfig.forCriticalEvent(),
                60, 1, IncidentSeverity.CRITICAL, 300, null, null, 1, USER_ID, T0, T0, 0L
        );
        DetectionEventInput plainError = event(UUID.randomUUID(), "ERROR", "Minor error", null, null, null, null);
        assertThat(ObservationClassifier.classify(critRule, plainError).kind()).isEqualTo(ObservationKind.IGNORED);
        DetectionEventInput fatal = event(UUID.randomUUID(), "FATAL", "OOM", null, null, null, null);
        assertThat(ObservationClassifier.classify(critRule, fatal).kind()).isEqualTo(ObservationKind.MATCHING_EVENT);
    }

    @Test
    void fingerprintsNormalizeVolatileIdentifiersWithoutMergingDistinctErrors() {
        DetectionEventInput e1 = new DetectionEventInput(
                UUID.randomUUID(), UUID.randomUUID(), "1", PROJECT_ID, SERVICE_ID, "PRODUCTION",
                "ERROR", "Database timeout for order 12345 req=a8098c1a-f86e-11da-bd1a-00112444be1e at 2026-12-04T10:00:00Z host 10.0.1.42",
                "java.sql.SQLTimeoutException", "OrderRepo", "at OrderRepo.save(OrderRepo.java:88)",
                null, null, null, null, "4bf92f3577b34da6a3ce929d0e0e4736", null, T0
        );
        DetectionEventInput e2 = new DetectionEventInput(
                UUID.randomUUID(), UUID.randomUUID(), "2", PROJECT_ID, SERVICE_ID, "PRODUCTION",
                "ERROR", "Database timeout for order 67890 req=b9198c1a-f86e-11da-bd1a-00112444be99 at 2026-12-04T10:00:12Z host 10.0.2.15",
                "java.sql.SQLTimeoutException", "OrderRepo", "at OrderRepo.save(OrderRepo.java:88)",
                null, null, null, null, null, null, T0
        );
        DetectionEventInput distinct = new DetectionEventInput(
                UUID.randomUUID(), UUID.randomUUID(), "3", PROJECT_ID, SERVICE_ID, "PRODUCTION",
                "ERROR", "NullPointerException in tax calculation for order 67890",
                "java.lang.NullPointerException", "TaxService", "at TaxService.calc(TaxService.java:14)",
                null, null, null, null, null, null, T0
        );
        DetectionEventInput devEnv = new DetectionEventInput(
                UUID.randomUUID(), UUID.randomUUID(), "4", PROJECT_ID, SERVICE_ID, "DEVELOPMENT",
                e1.level(), e1.message(), e1.exceptionType(), e1.loggerName(), e1.topStackFrame(),
                null, null, null, null, null, null, T0
        );

        assertThat(fingerprinter.generateErrorFingerprint(e1)).isEqualTo(fingerprinter.generateErrorFingerprint(e2));
        assertThat(fingerprinter.generateErrorFingerprint(e1)).isNotEqualTo(fingerprinter.generateErrorFingerprint(distinct));
        assertThat(fingerprinter.generateErrorFingerprint(e1)).isNotEqualTo(fingerprinter.generateErrorFingerprint(devEnv));

        DetectionRule traceRule = new DetectionRule(
                UUID.randomUUID(), PROJECT_ID, null, "Trace rule", null, RuleType.ERROR_COUNT, RuleStatus.ACTIVE,
                "PRODUCTION", RuleCondition.empty(), GroupingStrategy.TRACE_ID, ThresholdConfig.forErrorCount(2),
                60, 1, IncidentSeverity.MEDIUM, 60, null, null, 1, USER_ID, T0, T0, 0L
        );
        assertThat(fingerprinter.resolveGroupingFingerprint(traceRule, e2))
                .isEqualTo(fingerprinter.generateErrorFingerprint(e2));
    }

    @Test
    void enforcesRuleValidationRegistryDuplicatesAndEscalation() {
        assertThatThrownBy(() -> new DetectionRuleRegistryDuplicateCheck())
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> rule(RuleType.ERROR_RATE, ThresholdConfig.forErrorRate(150.0), 60, 10, IncidentSeverity.HIGH))
                .isInstanceOf(InvalidDetectionThresholdException.class);

        DetectionRule rule = rule(RuleType.ERROR_COUNT, new ThresholdConfig(5, null, null, null, 3), 60, 1, IncidentSeverity.HIGH);
        assertThat(rule.withStatus(RuleStatus.ARCHIVED, T0).isApplicableTo(event(UUID.randomUUID(), "ERROR", "x", null, null, null, null))).isFalse();
        assertThatThrownBy(() -> rule.withStatus(RuleStatus.ARCHIVED, T0).withStatus(RuleStatus.ACTIVE, T0))
                .isInstanceOf(InvalidDetectionRuleException.class);

        assertThat(new SeverityClassifier().classify(rule, 15, 5)).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(new SeverityClassifier().classify(rule, 6, 5)).isEqualTo(IncidentSeverity.HIGH);
    }

    private DetectionRule rule(RuleType type, ThresholdConfig tc, int windowSec, int minSamples, IncidentSeverity sev) {
        return new DetectionRule(
                UUID.randomUUID(), PROJECT_ID, null, "Rule-" + type, null, type, RuleStatus.ACTIVE,
                "PRODUCTION", new RuleCondition(Set.of("ERROR", "FATAL"), Set.of(), Set.of(), List.of(), null, Set.of()),
                GroupingStrategy.ERROR_FINGERPRINT, tc, windowSec, minSamples, sev, 300, null, null, 1, USER_ID, T0, T0, 0L
        );
    }

    private DetectionEventInput event(
            UUID logId, String level, String message, String category, String reqId, Integer status, Long duration
    ) {
        return new DetectionEventInput(
                UUID.randomUUID(), logId, "src-" + logId, PROJECT_ID, SERVICE_ID, "PRODUCTION",
                level, message, null, null, null, category, reqId, status, duration, null, null, T0
        );
    }

    private static final class DetectionRuleRegistryDuplicateCheck {
        DetectionRuleRegistryDuplicateCheck() {
            new DetectionStrategyRegistry(List.of(new CriticalEventStrategy(), new CriticalEventStrategy()));
        }
    }
}
