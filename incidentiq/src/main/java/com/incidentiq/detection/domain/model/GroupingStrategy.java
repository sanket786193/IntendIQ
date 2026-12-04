package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.InvalidGroupingStrategyException;
import java.util.Locale;

public enum GroupingStrategy {
    SERVICE,
    ERROR_FINGERPRINT,
    TRACE_ID;

    public static GroupingStrategy fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return ERROR_FINGERPRINT;
        }
        try {
            return GroupingStrategy.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidGroupingStrategyException("Unsupported grouping strategy: " + raw);
        }
    }
}
