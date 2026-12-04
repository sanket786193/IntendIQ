package com.incidentiq.ingestion.domain.model;

import com.incidentiq.ingestion.domain.exception.InvalidTraceContextException;
import java.util.Locale;
import java.util.regex.Pattern;

public record SpanId(String value) {

    private static final Pattern HEX_16 = Pattern.compile("^[0-9a-f]{16}$");

    public SpanId {
        if (value == null || value.isBlank()) {
            throw new InvalidTraceContextException("spanId must not be blank when provided");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!HEX_16.matcher(normalized).matches()) {
            throw new InvalidTraceContextException("spanId must be 16 hexadecimal characters");
        }
        value = normalized;
    }

    public static SpanId ofNullable(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return new SpanId(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}
