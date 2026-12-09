package com.incidentiq.rag.domain.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure domain sanitizer removing credentials, private keys, tokens, control characters,
 * and delimiter-breakout sequences before chunking, embedding, indexing, or retrieval.
 */
public final class DocumentSanitizer {

    private static final String REDACTED = "[REDACTED]";
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]");
    private static final Pattern KV_SECRET_PATTERN = Pattern.compile(
            "(?i)\\b(password|passwd|pwd|secret|api[_-]?key|token|access[_-]?token|refresh[_-]?token|authorization|cookie|session[_-]?id|private[_-]?key|client[_-]?secret)\\s*([=:])\\s*(?:\"[^\"]{0,512}\"|'[^']{0,512}'|[^\\s,;]{1,512})"
    );
    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{8,1024}");
    private static final Pattern JWT_PATTERN = Pattern.compile("\\beyJ[A-Za-z0-9_-]{4,256}\\.[A-Za-z0-9_-]{4,512}\\.[A-Za-z0-9_-]{4,512}\\b");
    private static final Pattern OPENAI_KEY_PATTERN = Pattern.compile("\\bsk-(?:proj-|svcacct-)?[A-Za-z0-9_-]{16,128}\\b");
    private static final Pattern IIQ_KEY_PATTERN = Pattern.compile("\\biiq_(?:dev|stg|prod)_[a-z0-9]{12}\\.[A-Za-z0-9_-]{20,128}\\b");
    private static final Pattern URI_CREDS_PATTERN = Pattern.compile("(?i)(://[^\\s:@/]{1,128}:)[^\\s@/]{1,128}(@)");
    private static final Pattern PEM_KEY_PATTERN = Pattern.compile(
            "-----BEGIN [A-Z0-9 ]{0,32}PRIVATE KEY-----[\\s\\S]{0,4096}?-----END [A-Z0-9 ]{0,32}PRIVATE KEY-----"
    );

    private DocumentSanitizer() {
    }

    public static String sanitizeAndBound(String input, int maxLength) {
        if (input == null) {
            return null;
        }
        String normalizedNewlines = input.replace("\r\n", "\n").replace('\r', '\n');
        String cleaned = CONTROL_CHARS.matcher(normalizedNewlines).replaceAll("").trim();
        if (cleaned.isEmpty()) {
            return "";
        }
        cleaned = PEM_KEY_PATTERN.matcher(cleaned).replaceAll(REDACTED);
        cleaned = URI_CREDS_PATTERN.matcher(cleaned).replaceAll("$1" + REDACTED + "$2");
        cleaned = IIQ_KEY_PATTERN.matcher(cleaned).replaceAll(REDACTED);
        cleaned = OPENAI_KEY_PATTERN.matcher(cleaned).replaceAll(REDACTED);
        cleaned = BEARER_PATTERN.matcher(cleaned).replaceAll("Bearer " + REDACTED);
        cleaned = JWT_PATTERN.matcher(cleaned).replaceAll(REDACTED);
        cleaned = redactKeyValues(cleaned);

        cleaned = cleaned.replace("<", "&lt;").replace(">", "&gt;");

        if (maxLength > 0 && cleaned.length() > maxLength) {
            return cleaned.substring(0, maxLength);
        }
        return cleaned;
    }

    public static String sanitizeSingleLine(String input, int maxLength) {
        String s = sanitizeAndBound(input, maxLength);
        return s == null ? null : s.replace('\n', ' ').trim();
    }

    private static String redactKeyValues(String input) {
        Matcher matcher = KV_SECRET_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String replacement = Matcher.quoteReplacement(matcher.group(1) + matcher.group(2) + REDACTED);
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
