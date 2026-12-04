package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deterministic declarative matching condition without arbitrary script, regex, or SQL expressions.
 */
public record RuleCondition(
        Set<String> levels,
        Set<String> exceptionTypes,
        Set<String> criticalExceptions,
        List<String> messageContains,
        String eventCategory,
        Set<Integer> failureHttpStatuses
) {
    private static final Set<String> ALLOWED_LEVELS = Set.of("TRACE", "DEBUG", "INFO", "WARN", "ERROR", "FATAL");
    private static final Set<Integer> DEFAULT_FAILURE_STATUSES = Set.of(500, 502, 503, 504);

    public RuleCondition {
        levels = normalizeLevels(levels);
        exceptionTypes = normalizeStrings(exceptionTypes, 255, "exceptionTypes");
        criticalExceptions = normalizeStrings(criticalExceptions, 255, "criticalExceptions");
        messageContains = normalizeLiterals(messageContains);
        eventCategory = eventCategory == null || eventCategory.isBlank()
                ? null
                : eventCategory.trim().toUpperCase(Locale.ROOT);
        if (eventCategory != null && eventCategory.length() > 100) {
            throw new InvalidDetectionRuleException("eventCategory must not exceed 100 characters");
        }
        if (failureHttpStatuses != null) {
            for (Integer status : failureHttpStatuses) {
                if (status == null || status < 100 || status > 599) {
                    throw new InvalidDetectionRuleException("failureHttpStatuses must contain valid HTTP status codes (100..599)");
                }
            }
            failureHttpStatuses = Set.copyOf(failureHttpStatuses);
        } else {
            failureHttpStatuses = Set.of();
        }
    }

    public static RuleCondition empty() {
        return new RuleCondition(Set.of(), Set.of(), Set.of(), List.of(), null, Set.of());
    }

    public boolean isFailureHttpStatus(Integer status) {
        if (status == null) {
            return false;
        }
        if (!failureHttpStatuses.isEmpty()) {
            return failureHttpStatuses.contains(status);
        }
        return status >= 500 && status <= 599;
    }

    public Set<Integer> effectiveFailureHttpStatuses() {
        return failureHttpStatuses.isEmpty() ? DEFAULT_FAILURE_STATUSES : failureHttpStatuses;
    }

    public boolean matchesErrorCriteria(DetectionEventInput event) {
        if (!levels.isEmpty() && (event.level() == null || !levels.contains(event.level().toUpperCase(Locale.ROOT)))) {
            return false;
        }
        if (!exceptionTypes.isEmpty()) {
            if (event.exceptionType() == null || !matchesAnyException(exceptionTypes, event.exceptionType())) {
                return false;
            }
        }
        if (!messageContains.isEmpty()) {
            String msgLower = event.message() == null ? "" : event.message().toLowerCase(Locale.ROOT);
            boolean matchedAny = messageContains.stream().anyMatch(needle -> msgLower.contains(needle.toLowerCase(Locale.ROOT)));
            if (!matchedAny) {
                return false;
            }
        }
        return eventCategory == null || eventCategory.equalsIgnoreCase(event.eventCategory());
    }

    public boolean matchesCriticalCriteria(DetectionEventInput event) {
        boolean hasCriticalLevels = !levels.isEmpty();
        boolean hasCriticalExceptions = !criticalExceptions.isEmpty();
        if (!hasCriticalLevels && !hasCriticalExceptions && messageContains.isEmpty()) {
            return "FATAL".equalsIgnoreCase(event.level());
        }
        boolean levelMatched = hasCriticalLevels && event.level() != null && levels.contains(event.level().toUpperCase(Locale.ROOT));
        boolean excMatched = hasCriticalExceptions && event.exceptionType() != null && matchesAnyException(criticalExceptions, event.exceptionType());
        boolean msgMatched = !messageContains.isEmpty() && event.message() != null
                && messageContains.stream().anyMatch(m -> event.message().toLowerCase(Locale.ROOT).contains(m.toLowerCase(Locale.ROOT)));
        return levelMatched || excMatched || msgMatched;
    }

    public boolean isRequestCompletionEvent(DetectionEventInput event) {
        String expectedCategory = eventCategory != null ? eventCategory : "HTTP_REQUEST_COMPLETED";
        return expectedCategory.equalsIgnoreCase(event.eventCategory());
    }

    private static boolean matchesAnyException(Set<String> configured, String actual) {
        for (String candidate : configured) {
            if (actual.equalsIgnoreCase(candidate) || actual.endsWith("." + candidate)) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> normalizeLevels(Set<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        return raw.stream()
                .map(s -> {
                    if (s == null || s.isBlank()) {
                        throw new InvalidDetectionRuleException("Log level filter must not be blank");
                    }
                    String upper = s.trim().toUpperCase(Locale.ROOT);
                    if ("WARNING".equals(upper)) {
                        upper = "WARN";
                    }
                    if (!ALLOWED_LEVELS.contains(upper)) {
                        throw new InvalidDetectionRuleException("Unsupported log level filter: " + s);
                    }
                    return upper;
                })
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> normalizeStrings(Set<String> raw, int maxLen, String field) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        if (raw.size() > 25) {
            throw new InvalidDetectionRuleException(field + " must not contain more than 25 entries");
        }
        return raw.stream()
                .map(s -> {
                    if (s == null || s.isBlank() || s.trim().length() > maxLen) {
                        throw new InvalidDetectionRuleException("Invalid entry in " + field);
                    }
                    return s.trim();
                })
                .collect(Collectors.toUnmodifiableSet());
    }

    private static List<String> normalizeLiterals(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        if (raw.size() > 10) {
            throw new InvalidDetectionRuleException("messageContains must not exceed 10 entries");
        }
        return raw.stream()
                .map(s -> {
                    if (s == null || s.isBlank() || s.trim().length() > 128) {
                        throw new InvalidDetectionRuleException("Invalid literal in messageContains");
                    }
                    return s.trim();
                })
                .toList();
    }
}
