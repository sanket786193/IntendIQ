package com.incidentiq.messaging.domain.service;

import java.util.regex.Pattern;

/**
 * Sanitizes exception messages before persistence in {@code outbox_events.last_error}
 * or Dead Letter Topic headers so secrets, tokens, or stack dumps are never leaked.
 */
public final class ErrorMessageSanitizer {

    private static final int MAX_LENGTH = 500;
    private static final Pattern CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|authorization|api[_-]?key|iiq_[a-z]+_[a-z0-9]+\\.[a-z0-9_-]+)\\s*[=:]?\\s*\\S{0,256}"
    );
    private static final Pattern URI_SECRET_PATTERN = Pattern.compile("(://[^\\s:@/]{1,64}:)[^\\s@/]{1,128}(@)");

    private ErrorMessageSanitizer() {
    }

    public static String sanitize(Throwable ex) {
        if (ex == null) {
            return "Unknown messaging failure";
        }
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String type = ex.getClass().getSimpleName();
        String msg = root.getMessage() != null ? root.getMessage() : ex.getMessage();
        return sanitize(type + (msg != null && !msg.isBlank() ? ": " + msg : ""));
    }

    public static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Unknown error";
        }
        String singleLine = raw.replace('\r', ' ').replace('\n', ' ').trim();
        String redacted = URI_SECRET_PATTERN.matcher(singleLine).replaceAll("$1[REDACTED]$2");
        redacted = CREDENTIAL_PATTERN.matcher(redacted).replaceAll("$1=[REDACTED]");
        return redacted.length() <= MAX_LENGTH ? redacted : redacted.substring(0, MAX_LENGTH);
    }
}
