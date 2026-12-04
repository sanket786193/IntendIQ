package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.UnsupportedRuleTypeException;
import java.util.Locale;

public enum RuleType {
    ERROR_COUNT,
    ERROR_RATE,
    LATENCY_THRESHOLD,
    CRITICAL_EVENT;

    public static RuleType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new UnsupportedRuleTypeException("Rule type must not be blank");
        }
        try {
            return RuleType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new UnsupportedRuleTypeException("Unsupported detection rule type: " + raw);
        }
    }
}
