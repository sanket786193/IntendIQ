package com.incidentiq.detection.domain.algorithm;

import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentFingerprint;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Deterministic versioned SHA-256 error fingerprinting and grouping key generator.
 * Uses linear-time bounded regex normalizers so UUIDs, timestamps, IPs, hex tokens,
 * and variable numeric IDs normalize into stable templates without over-merging
 * distinct exception classes or error verbs.
 */
public class ErrorFingerprintGenerator {

    private static final int MAX_NORMALIZE_LENGTH = 2048;
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b"
    );
    private static final Pattern ISO_TIMESTAMP_PATTERN = Pattern.compile(
            "\\b\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{1,9})?(?:Z|[+-]\\d{2}:?\\d{2})?\\b"
    );
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b"
    );
    private static final Pattern HEX_TOKEN_PATTERN = Pattern.compile(
            "\\b(?:0x)?[0-9a-fA-F]{12,64}\\b"
    );
    private static final Pattern NUMBER_PATTERN = Pattern.compile(
            "\\b\\d+\\b"
    );

    public IncidentFingerprint generateErrorFingerprint(DetectionEventInput event) {
        String template = normalizeMessageTemplate(event.message());
        String canonical = new StringBuilder(256)
                .append("v").append(IncidentFingerprint.CURRENT_VERSION).append('|')
                .append(event.projectId()).append('|')
                .append(event.serviceId()).append('|')
                .append(event.environment()).append('|')
                .append(safe(event.exceptionType())).append('|')
                .append(safe(event.loggerName())).append('|')
                .append(safe(event.topStackFrame())).append('|')
                .append(template)
                .toString();
        return new IncidentFingerprint(sha256Hex(canonical), IncidentFingerprint.CURRENT_VERSION);
    }

    public IncidentFingerprint resolveGroupingFingerprint(DetectionRule rule, DetectionEventInput event) {
        GroupingStrategy strategy = rule.groupingStrategy();
        return switch (strategy) {
            case SERVICE -> {
                String canonical = "SVC|v" + IncidentFingerprint.CURRENT_VERSION + "|"
                        + event.projectId() + "|" + event.serviceId() + "|" + event.environment();
                yield new IncidentFingerprint(sha256Hex(canonical), IncidentFingerprint.CURRENT_VERSION);
            }
            case TRACE_ID -> {
                if (event.traceId() != null && !event.traceId().isBlank()) {
                    String canonical = "TRACE|v" + IncidentFingerprint.CURRENT_VERSION + "|"
                            + event.projectId() + "|" + event.serviceId() + "|" + event.environment()
                            + "|" + event.traceId().trim().toLowerCase();
                    yield new IncidentFingerprint(sha256Hex(canonical), IncidentFingerprint.CURRENT_VERSION);
                }
                // Explicit documented fallback when traceId is absent: group by error template within service
                yield generateErrorFingerprint(event);
            }
            case ERROR_FINGERPRINT -> generateErrorFingerprint(event);
        };
    }

    public String normalizeMessageTemplate(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String bounded = message.length() <= MAX_NORMALIZE_LENGTH
                ? message.trim()
                : message.trim().substring(0, MAX_NORMALIZE_LENGTH);

        String normalized = UUID_PATTERN.matcher(bounded).replaceAll("<uuid>");
        normalized = ISO_TIMESTAMP_PATTERN.matcher(normalized).replaceAll("<timestamp>");
        normalized = IPV4_PATTERN.matcher(normalized).replaceAll("<ip>");
        normalized = HEX_TOKEN_PATTERN.matcher(normalized).replaceAll("<hex>");
        normalized = NUMBER_PATTERN.matcher(normalized).replaceAll("<number>");
        return normalized.replaceAll("\\s{2,}", " ").trim();
    }

    private String safe(String value) {
        return value == null ? "<none>" : value.trim();
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
