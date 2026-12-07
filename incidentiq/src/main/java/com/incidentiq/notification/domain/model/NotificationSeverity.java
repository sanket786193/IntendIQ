package com.incidentiq.notification.domain.model;

import java.util.Locale;

public enum NotificationSeverity {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    CRITICAL(4);

    private final int rank;

    NotificationSeverity(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public boolean meetsMinimum(NotificationSeverity minimum) {
        return minimum == null || this.rank >= minimum.rank;
    }

    public static NotificationSeverity fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return MEDIUM;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "CRITICAL", "FATAL", "P1" -> CRITICAL;
            case "HIGH", "ERROR", "P2" -> HIGH;
            case "MEDIUM", "WARN", "P3" -> MEDIUM;
            case "LOW", "INFO", "P4" -> LOW;
            default -> NotificationSeverity.valueOf(normalized);
        };
    }
}
