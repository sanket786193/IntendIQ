package com.incidentiq.detection.domain.service;

import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.RuleType;

/**
 * Classifies an incoming sanitized log event against a specific {@link DetectionRule}
 * into an observation record or non-matching heartbeat/ignore classification.
 */
public final class ObservationClassifier {

    public static final String HEARTBEAT_GROUP_KEY = "__SVC_HEARTBEAT__";

    private ObservationClassifier() {
    }

    public static ClassifiedObservation classify(DetectionRule rule, DetectionEventInput event) {
        RuleType type = rule.ruleType();
        return switch (type) {
            case ERROR_COUNT -> {
                if (rule.conditions().matchesErrorCriteria(event)) {
                    yield new ClassifiedObservation(
                            ObservationKind.MATCHING_EVENT,
                            "log:" + event.logId(),
                            true,
                            true,
                            false,
                            null,
                            "ERROR_MATCH"
                    );
                }
                yield nonMatchingHeartbeat(event);
            }
            case CRITICAL_EVENT -> {
                if (rule.conditions().matchesCriticalCriteria(event)) {
                    yield new ClassifiedObservation(
                            ObservationKind.MATCHING_EVENT,
                            "log:" + event.logId(),
                            true,
                            true,
                            false,
                            null,
                            "CRITICAL_EVENT_MATCH"
                    );
                }
                yield nonMatchingHeartbeat(event);
            }
            case ERROR_RATE -> {
                if (!rule.conditions().isRequestCompletionEvent(event) || event.httpStatus() == null) {
                    yield ClassifiedObservation.ignored();
                }
                String dedupKey = requestOrLogDedupKey(event);
                boolean failed = rule.conditions().isFailureHttpStatus(event.httpStatus());
                yield new ClassifiedObservation(
                        failed ? ObservationKind.MATCHING_EVENT : ObservationKind.SAMPLE_ONLY,
                        dedupKey,
                        true,
                        failed,
                        false,
                        event.durationMs(),
                        failed ? "HTTP_REQUEST_ERROR" : "HTTP_REQUEST_SAMPLE"
                );
            }
            case LATENCY_THRESHOLD -> {
                if (!rule.conditions().isRequestCompletionEvent(event)
                        || event.durationMs() == null
                        || event.durationMs() < 0L) {
                    yield ClassifiedObservation.ignored();
                }
                long thresholdMs = rule.thresholdConfig().latencyThresholdMs() != null
                        ? rule.thresholdConfig().latencyThresholdMs()
                        : 2000L;
                String dedupKey = requestOrLogDedupKey(event);
                boolean slow = event.durationMs() >= thresholdMs;
                yield new ClassifiedObservation(
                        slow ? ObservationKind.MATCHING_EVENT : ObservationKind.SAMPLE_ONLY,
                        dedupKey,
                        true,
                        false,
                        slow,
                        event.durationMs(),
                        slow ? "LATENCY_VIOLATION" : "HTTP_REQUEST_SAMPLE"
                );
            }
        };
    }

    private static ClassifiedObservation nonMatchingHeartbeat(DetectionEventInput event) {
        if ("INFO".equalsIgnoreCase(event.level()) || "WARN".equalsIgnoreCase(event.level())
                || "DEBUG".equalsIgnoreCase(event.level())) {
            long minuteBucket = event.occurredAt().getEpochSecond() / 60L;
            return new ClassifiedObservation(
                    ObservationKind.SERVICE_HEARTBEAT,
                    "hb:" + event.serviceId() + ":" + event.environment() + ":" + minuteBucket,
                    true,
                    false,
                    false,
                    null,
                    "SERVICE_HEARTBEAT"
            );
        }
        return ClassifiedObservation.ignored();
    }

    private static String requestOrLogDedupKey(DetectionEventInput event) {
        if (event.requestId() != null && !event.requestId().isBlank()) {
            String trimmed = event.requestId().trim();
            return "req:" + (trimmed.length() <= 150 ? trimmed : trimmed.substring(0, 150));
        }
        return "log:" + event.logId();
    }

    public enum ObservationKind {
        MATCHING_EVENT,
        SAMPLE_ONLY,
        SERVICE_HEARTBEAT,
        IGNORED
    }

    public record ClassifiedObservation(
            ObservationKind kind,
            String dedupKey,
            boolean isSample,
            boolean isError,
            boolean isLatencyViolation,
            Long durationMs,
            String evidenceType
    ) {
        public static ClassifiedObservation ignored() {
            return new ClassifiedObservation(ObservationKind.IGNORED, null, false, false, false, null, null);
        }
    }
}
