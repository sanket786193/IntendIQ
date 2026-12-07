package com.incidentiq.dashboard.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

public enum DashboardTimeRange {
    LAST_1H("1H", Duration.ofHours(1), "5 minutes"),
    LAST_24H("24H", Duration.ofHours(24), "1 hour"),
    LAST_7D("7D", Duration.ofDays(7), "6 hours"),
    LAST_30D("30D", Duration.ofDays(30), "1 day");

    private final String code;
    private final Duration duration;
    private final String pgInterval;

    DashboardTimeRange(String code, Duration duration, String pgInterval) {
        this.code = code;
        this.duration = duration;
        this.pgInterval = pgInterval;
    }

    public String code() {
        return code;
    }

    public Duration duration() {
        return duration;
    }

    public String pgInterval() {
        return pgInterval;
    }

    public Instant startFrom(Instant now) {
        return now.minus(duration);
    }

    public static DashboardTimeRange fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return LAST_24H;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        for (DashboardTimeRange r : values()) {
            if (r.code.equals(norm) || r.name().equals(norm)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Unsupported dashboard range: " + raw + ". Supported: 1H, 24H, 7D, 30D");
    }
}
