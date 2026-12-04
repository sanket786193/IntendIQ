package com.incidentiq.ingestion.domain.model;

import com.incidentiq.ingestion.domain.exception.InvalidTraceContextException;
import java.util.Locale;
import java.util.regex.Pattern;

public record TraceId(String value) {

    private static final Pattern HEX_32 = Pattern.compile("^[0-9a-f]{32}$");

    public TraceId {
        if (value == null || value.isBlank()) {
            throw new InvalidTraceContextException("traceId must not be blank when provided");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!HEX_32.matcher(normalized).matches()) {
            throw new InvalidTraceContextException("traceId must be 32 hexadecimal characters");
        }
        value = normalized;
    }

    public static TraceId ofNullable(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return new TraceId(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}
