package com.incidentiq.ingestion.domain.service.sanitization;

import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer.NormalizedLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Computes a deterministic SHA-256 content fingerprint over normalized and sanitized
 * log event fields (excluding server-assigned {@code id} and {@code ingestedAt}) so
 * idempotent retries can be distinguished from conflicting {@code eventId} reuse.
 */
public class LogContentFingerprinter {

    public String fingerprint(UUID serviceId, NormalizedLog log) {
        StringBuilder canonical = new StringBuilder(512);
        appendField(canonical, serviceId.toString());
        appendField(canonical, log.eventId().value());
        appendField(canonical, log.level().name());
        appendField(canonical, log.message());
        appendField(canonical, log.loggerName());
        appendField(canonical, log.threadName());
        appendField(canonical, log.traceId() != null ? log.traceId().value() : null);
        appendField(canonical, log.spanId() != null ? log.spanId().value() : null);
        appendField(canonical, log.correlationId() != null ? log.correlationId().value() : null);
        appendField(canonical, log.exceptionType());
        appendField(canonical, log.stackTrace());
        appendField(canonical, log.serviceVersion());
        appendField(canonical, log.occurredAt().toString());
        appendCanonicalValue(canonical, log.attributes().values());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private void appendField(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("<null>");
        } else {
            sb.append(value.length()).append(':').append(value);
        }
        sb.append('|');
    }

    private void appendCanonicalValue(StringBuilder sb, Object value) {
        switch (value) {
            case null -> sb.append("null");
            case String s -> sb.append('"').append(s.length()).append(':').append(s).append('"');
            case Number n -> sb.append("num:").append(n);
            case Boolean b -> sb.append(b);
            case Map<?, ?> map -> {
                TreeMap<String, Object> sorted = new TreeMap<>();
                map.forEach((k, v) -> sorted.put(String.valueOf(k), v));
                sb.append('{');
                boolean first = true;
                for (Map.Entry<String, Object> e : sorted.entrySet()) {
                    if (!first) {
                        sb.append(',');
                    }
                    first = false;
                    sb.append(e.getKey()).append('=');
                    appendCanonicalValue(sb, e.getValue());
                }
                sb.append('}');
            }
            case List<?> list -> {
                sb.append('[');
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) {
                        sb.append(',');
                    }
                    appendCanonicalValue(sb, list.get(i));
                }
                sb.append(']');
            }
            default -> sb.append(value);
        }
    }
}
