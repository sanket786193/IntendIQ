package com.incidentiq.notification.domain.service;

import java.util.regex.Pattern;

/**
 * Pure domain sanitizer for notification subjects, HTML email bodies, webhook payloads,
 * and error summaries (prevents CRLF email header injection, stored XSS, and secret leaks).
 */
public final class NotificationContentSanitizer {

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(sk-proj-[A-Za-z0-9_-]{8,}|Bearer\\s+[A-Za-z0-9._-]+|xox[baprs]-[A-Za-z0-9-]+|whsec_[A-Za-z0-9]+)"
    );
    private static final Pattern KV_SECRET_PATTERN = Pattern.compile(
            "(?i)(password|passwd|secret|api_key|apikey|token|authorization)=([^\\s,;]+)"
    );

    private NotificationContentSanitizer() {
    }

    public static String singleLine(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replace('\r', ' ').replace('\n', ' ').replaceAll("[\\p{Cntrl}&&[^\t]]", " ").trim();
        cleaned = redactSecrets(cleaned);
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }

    public static String textBlock(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[\\p{Cntrl}&&[^\n\t]]", "").trim();
        cleaned = redactSecrets(cleaned);
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }

    public static String redactSecrets(String raw) {
        if (raw == null) {
            return "";
        }
        String first = SECRET_PATTERN.matcher(raw).replaceAll("[REDACTED]");
        return KV_SECRET_PATTERN.matcher(first).replaceAll("$1=[REDACTED]");
    }

    public static String escapeHtml(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    public static String sanitizeRelativeActionUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return "/";
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.contains("://")) {
            return "/";
        }
        return singleLine(trimmed, 512);
    }

    public static String maskUrlForDisplay(String url) {
        if (url == null || url.isBlank()) {
            return "***";
        }
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) {
            return "***";
        }
        int pathStart = url.indexOf('/', schemeEnd + 3);
        String hostPart = pathStart > 0 ? url.substring(0, pathStart) : url;
        return hostPart + "/***";
    }
}
