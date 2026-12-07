package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidResolutionException;
import java.util.Locale;

public enum ResolutionCategory {
    CODE_FIX,
    CONFIG_CHANGE,
    INFRASTRUCTURE,
    ROLLBACK,
    EXTERNAL_DEPENDENCY,
    FALSE_POSITIVE,
    OTHER;

    public static ResolutionCategory fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return OTHER;
        }
        try {
            return ResolutionCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidResolutionException("Unsupported resolutionCategory: " + raw);
        }
    }
}
