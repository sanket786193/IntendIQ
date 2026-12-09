package com.incidentiq.incident.domain.service;

import java.util.Locale;

/**
 * Deterministic rule-driven title generator for automatically detected incidents.
 * Does not invoke any LLM or external service.
 */
public final class IncidentTitleGenerator {

    private IncidentTitleGenerator() {
    }

    public static String generateTitle(
            String serviceName,
            String ruleType,
            String detectionReason,
            double observedValue,
            double threshold,
            int windowSeconds
    ) {
        String safeService = (serviceName != null && !serviceName.isBlank()) ? serviceName.trim() : "Service";
        String summary;
        String normalizedReason = detectionReason == null ? "" : detectionReason.toLowerCase(Locale.ROOT);
        String normalizedRule = ruleType == null ? "" : ruleType.trim().toUpperCase(Locale.ROOT);

        if (normalizedReason.contains("timeout") || normalizedReason.contains("connection")) {
            summary = "Repeated database or downstream connection failures";
        } else {
            summary = switch (normalizedRule) {
                case "ERROR_COUNT" -> String.format(
                        Locale.ROOT,
                        "Elevated error burst (%.0f errors in %ds)",
                        observedValue,
                        windowSeconds
                );
                case "ERROR_RATE" -> String.format(
                        Locale.ROOT,
                        "Elevated HTTP failure rate (%.1f%% in %ds)",
                        observedValue,
                        windowSeconds
                );
                case "LATENCY_THRESHOLD" -> String.format(
                        Locale.ROOT,
                        "Sustained latency SLO breach (%.0f slow requests in %ds)",
                        observedValue,
                        windowSeconds
                );
                case "CRITICAL_EVENT" -> "Critical runtime failure detected";
                default -> String.format(
                        Locale.ROOT,
                        "Automated detection threshold exceeded (%.1f >= %.1f)",
                        observedValue,
                        threshold
                );
            };
        }

        String raw = safeService + " — " + summary;
        return IncidentTextSanitizer.sanitizeAndBound(raw, 255);
    }
}
