package com.incidentiq.ingestion.domain.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable wrapper around normalized and sanitized structured log attributes.
 */
public record LogAttributes(Map<String, Object> values) {

    public static final LogAttributes EMPTY = new LogAttributes(Collections.emptyMap());

    public LogAttributes {
        values = values == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static LogAttributes of(Map<String, Object> raw) {
        return (raw == null || raw.isEmpty()) ? EMPTY : new LogAttributes(raw);
    }
}
