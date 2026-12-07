package com.incidentiq.monitoring.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.encoder.EncoderBase;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Dependency-free Logback JSON encoder emitting single-line structured JSON logs
 * with MDC correlation/trace IDs and automatic secret/CRLF sanitization.
 */
public class StructuredJsonLogbackEncoder extends EncoderBase<ILoggingEvent> {

    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9\\-._~+/]+=*");
    private static final Pattern SECRET_KV_PATTERN = Pattern.compile(
            "(?i)(password|secret|apiKey|api_key|token|authorization|privateKey)\\s*([=:])\\s*([^\\s,;\"'}]+)");

    @Override
    public byte[] headerBytes() {
        return new byte[0];
    }

    @Override
    public byte[] encode(ILoggingEvent event) {
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        appendField(sb, "timestamp", Instant.ofEpochMilli(event.getTimeStamp()).toString());
        sb.append(',');
        appendField(sb, "level", event.getLevel().toString());
        sb.append(',');
        appendField(sb, "logger", event.getLoggerName());
        sb.append(',');
        appendField(sb, "thread", event.getThreadName());
        sb.append(',');
        appendField(sb, "message", sanitizeText(event.getFormattedMessage()));

        Map<String, String> mdc = event.getMDCPropertyMap();
        if (mdc != null) {
            appendOptionalField(sb, "correlationId", mdc.get("correlationId"));
            appendOptionalField(sb, "traceId", mdc.get("traceId"));
            appendOptionalField(sb, "spanId", mdc.get("spanId"));
        }

        if (event.getThrowableProxy() != null) {
            sb.append(',');
            appendField(sb, "exception", sanitizeText(ThrowableProxyUtil.asString(event.getThrowableProxy())));
        }

        sb.append("}\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] footerBytes() {
        return new byte[0];
    }

    public static String sanitizeText(String raw) {
        if (raw == null) {
            return "";
        }
        String singleLine = raw.replace('\r', ' ').replace('\n', ' ');
        String maskedBearer = BEARER_PATTERN.matcher(singleLine).replaceAll("$1[REDACTED]");
        return SECRET_KV_PATTERN.matcher(maskedBearer).replaceAll("$1$2[REDACTED]");
    }

    private void appendOptionalField(StringBuilder sb, String key, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(',');
            appendField(sb, key, sanitizeText(value));
        }
    }

    private void appendField(StringBuilder sb, String key, String value) {
        sb.append('"').append(escapeJson(key)).append("\":\"").append(escapeJson(value)).append('"');
    }

    private String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
