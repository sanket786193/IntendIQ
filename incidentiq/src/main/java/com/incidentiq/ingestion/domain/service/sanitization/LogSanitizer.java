package com.incidentiq.ingestion.domain.service.sanitization;

import com.incidentiq.ingestion.domain.model.LogAttributes;
import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer.NormalizedLog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Defense-in-depth sanitization pipeline redacting sensitive credentials, tokens,
 * embedded URL passwords, private keys, and Luhn-valid payment card sequences from
 * log messages, stack traces, and structured attributes before persistence.
 *
 * <p>Uses linear-time non-backtracking regex patterns on length-bounded inputs to prevent ReDoS.
 */
public class LogSanitizer {

    private static final String REDACTED = "[REDACTED]";

    // Key=value / key:value patterns without nested quantifiers (ReDoS-safe)
    private static final Pattern KV_SECRET_PATTERN = Pattern.compile(
            "(?i)\\b(password|passwd|pwd|secret|api[_-]?key|token|access[_-]?token|refresh[_-]?token|authorization|cookie|session[_-]?id|private[_-]?key)\\s*([=:])\\s*(?:\"[^\"]{0,512}\"|'[^']{0,512}'|[^\\s,;]{1,512})"
    );
    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{8,1024}"
    );
    private static final Pattern JWT_PATTERN = Pattern.compile(
            "\\beyJ[A-Za-z0-9_-]{4,256}\\.[A-Za-z0-9_-]{4,512}\\.[A-Za-z0-9_-]{4,512}\\b"
    );
    private static final Pattern IIQ_KEY_PATTERN = Pattern.compile(
            "\\biiq_(?:dev|stg|prod)_[a-z0-9]{12}\\.[A-Za-z0-9_-]{20,128}\\b"
    );
    private static final Pattern URI_CREDENTIALS_PATTERN = Pattern.compile(
            "(?i)(://[^\\s:@/]{1,128}:)[^\\s@/]{1,128}(@)"
    );
    private static final Pattern PEM_KEY_PATTERN = Pattern.compile(
            "-----BEGIN [A-Z0-9 ]{0,32}PRIVATE KEY-----[\\s\\S]{0,4096}?-----END [A-Z0-9 ]{0,32}PRIVATE KEY-----"
    );
    private static final Pattern CARD_CANDIDATE_PATTERN = Pattern.compile(
            "\\b(?:\\d[ -]?){13,19}\\b"
    );

    private final LogSanitizationPolicy policy;

    public LogSanitizer(LogSanitizationPolicy policy) {
        this.policy = policy;
    }

    public NormalizedLog sanitize(NormalizedLog normalized) {
        String cleanMessage = sanitizeText(normalized.message());
        String cleanStackTrace = normalized.stackTrace() == null ? null : sanitizeText(normalized.stackTrace());
        LogAttributes cleanAttributes = LogAttributes.of(sanitizeMap(normalized.attributes().values()));

        return new NormalizedLog(
                normalized.eventId(),
                normalized.level(),
                cleanMessage,
                normalized.loggerName(),
                normalized.threadName(),
                normalized.traceId(),
                normalized.spanId(),
                normalized.correlationId(),
                normalized.exceptionType(),
                cleanStackTrace,
                cleanAttributes,
                normalized.serviceVersion(),
                normalized.occurredAt()
        );
    }

    public String sanitizeText(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String result = PEM_KEY_PATTERN.matcher(input).replaceAll(REDACTED);
        result = URI_CREDENTIALS_PATTERN.matcher(result).replaceAll("$1" + REDACTED + "$2");
        result = IIQ_KEY_PATTERN.matcher(result).replaceAll(REDACTED);
        result = BEARER_PATTERN.matcher(result).replaceAll("Bearer " + REDACTED);
        result = JWT_PATTERN.matcher(result).replaceAll(REDACTED);
        result = redactKeyValues(result);
        result = redactPaymentCards(result);
        return result;
    }

    private String redactKeyValues(String input) {
        Matcher matcher = KV_SECRET_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String replacement = Matcher.quoteReplacement(matcher.group(1) + matcher.group(2) + REDACTED);
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String redactPaymentCards(String input) {
        Matcher matcher = CARD_CANDIDATE_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String candidate = matcher.group();
            if (isValidLuhnCard(candidate)) {
                matcher.appendReplacement(sb, REDACTED);
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(candidate));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private boolean isValidLuhnCard(String candidate) {
        StringBuilder digits = new StringBuilder(19);
        for (int i = 0; i < candidate.length(); i++) {
            char ch = candidate.charAt(i);
            if (Character.isDigit(ch)) {
                digits.append(ch);
            }
        }
        int len = digits.length();
        if (len < 13 || len > 19) {
            return false;
        }
        int sum = 0;
        boolean alternate = false;
        for (int i = len - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (alternate) {
                n *= 2;
                if (n > 9) {
                    n -= 9;
                }
            }
            sum += n;
            alternate = !alternate;
        }
        return sum % 10 == 0;
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            if (policy.isSensitiveKey(key)) {
                result.put(key, REDACTED);
            } else {
                result.put(key, sanitizeValue(entry.getValue()));
            }
        }
        return result;
    }

    private Object sanitizeValue(Object value) {
        return switch (value) {
            case null -> null;
            case String s -> sanitizeText(s);
            case Map<?, ?> map -> {
                Map<String, Object> typed = new LinkedHashMap<>();
                map.forEach((k, v) -> typed.put(String.valueOf(k), v));
                yield sanitizeMap(typed);
            }
            case List<?> list -> {
                List<Object> sanitizedList = new ArrayList<>(list.size());
                for (Object item : list) {
                    sanitizedList.add(sanitizeValue(item));
                }
                yield sanitizedList;
            }
            default -> value;
        };
    }
}
