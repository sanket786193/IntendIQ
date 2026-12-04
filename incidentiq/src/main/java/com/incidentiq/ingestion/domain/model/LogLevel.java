package com.incidentiq.ingestion.domain.model;

import com.incidentiq.ingestion.domain.exception.InvalidLogLevelException;
import java.util.Locale;

/**
 * Standardized log severity levels with documented alias mapping (e.g., WARNING -> WARN).
 */
public enum LogLevel {
    TRACE,
    DEBUG,
    INFO,
    WARN,
    ERROR,
    FATAL;

    public static LogLevel fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidLogLevelException("Log level must not be blank");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("WARNING".equals(normalized)) {
            return WARN;
        }
        try {
            return LogLevel.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new InvalidLogLevelException("Unsupported log level: " + raw);
        }
    }
}
