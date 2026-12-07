package com.incidentiq.notification.domain.model;

import java.util.Locale;

public enum NotificationChannel {
    IN_APP,
    EMAIL,
    SLACK,
    WEBHOOK;

    public static NotificationChannel fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Notification channel must not be blank");
        }
        return NotificationChannel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
