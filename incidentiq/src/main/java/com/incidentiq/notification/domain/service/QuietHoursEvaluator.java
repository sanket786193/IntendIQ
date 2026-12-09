package com.incidentiq.notification.domain.service;

import com.incidentiq.notification.domain.exception.NotificationValidationException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Evaluates quiet-hour windows safely across same-day ranges (e.g. 09:00-17:00)
 * and midnight-crossing windows (e.g. 22:00-07:00) in the user's configured timezone.
 */
public final class QuietHoursEvaluator {

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private QuietHoursEvaluator() {
    }

    public static void validateConfiguration(boolean enabled, String startHhmm, String endHhmm, String timezoneId) {
        try {
            ZoneId.of(timezoneId == null || timezoneId.isBlank() ? "UTC" : timezoneId.trim());
        } catch (DateTimeException ex) {
            throw new NotificationValidationException("Invalid timezoneId: " + timezoneId);
        }
        if (!enabled) {
            return;
        }
        if (startHhmm == null || endHhmm == null) {
            throw new NotificationValidationException("quietHoursStart and quietHoursEnd are required when quiet hours are enabled");
        }
        parseTime(startHhmm, "quietHoursStart");
        parseTime(endHhmm, "quietHoursEnd");
    }

    public static LocalTime parseTime(String raw, String field) {
        try {
            return LocalTime.parse(raw.trim(), HHMM);
        } catch (DateTimeParseException ex) {
            throw new NotificationValidationException(field + " must be in HH:mm (24h) format");
        }
    }

    public static boolean isWithinQuietHours(
            boolean enabled,
            String startHhmm,
            String endHhmm,
            String timezoneId,
            Instant timestamp
    ) {
        if (!enabled || startHhmm == null || endHhmm == null || timestamp == null) {
            return false;
        }
        ZoneId zone = ZoneId.of(timezoneId == null || timezoneId.isBlank() ? "UTC" : timezoneId.trim());
        LocalTime start = parseTime(startHhmm, "quietHoursStart");
        LocalTime end = parseTime(endHhmm, "quietHoursEnd");
        if (start.equals(end)) {
            return false;
        }
        LocalTime localNow = ZonedDateTime.ofInstant(timestamp, zone).toLocalTime();
        if (start.isBefore(end)) {
            return !localNow.isBefore(start) && localNow.isBefore(end);
        }
        // Spans midnight (e.g. 22:00 -> 07:00)
        return !localNow.isBefore(start) || localNow.isBefore(end);
    }
}
