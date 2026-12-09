package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidResolutionException;
import java.util.Locale;

public enum RootCauseStatus {
    UNKNOWN,
    SUSPECTED,
    CONFIRMED;

    public static RootCauseStatus fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNKNOWN;
        }
        try {
            return RootCauseStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidResolutionException("Unsupported rootCauseStatus: " + raw);
        }
    }
}
