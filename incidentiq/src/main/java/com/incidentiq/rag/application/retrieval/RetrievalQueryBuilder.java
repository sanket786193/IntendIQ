package com.incidentiq.rag.application.retrieval;

import com.incidentiq.rag.domain.service.DocumentSanitizer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministically builds bounded, sanitized retrieval queries from active incident context,
 * stripping volatile UUIDs/hex IDs while preserving service name, exception types, and symptoms.
 */
@Component
public class RetrievalQueryBuilder {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b"
    );
    private static final Pattern LONG_HEX = Pattern.compile("\\b[0-9a-fA-F]{16,64}\\b");
    private static final int MAX_QUERY_CHARS = 600;

    public String buildIncidentQuery(
            String serviceName,
            String environment,
            String title,
            String exceptionType,
            String detectionReason,
            List<String> symptomLines
    ) {
        List<String> parts = new ArrayList<>();
        addClean(parts, serviceName);
        addClean(parts, environment);
        addClean(parts, title);
        addClean(parts, exceptionType);
        addClean(parts, detectionReason);
        if (symptomLines != null) {
            symptomLines.stream().limit(3).forEach(line -> addClean(parts, line));
        }

        String joined = String.join(" ", parts);
        joined = UUID_PATTERN.matcher(joined).replaceAll("");
        joined = LONG_HEX.matcher(joined).replaceAll("");
        joined = joined.replaceAll("\\s+", " ").trim();
        return DocumentSanitizer.sanitizeSingleLine(joined, MAX_QUERY_CHARS);
    }

    private void addClean(List<String> parts, String raw) {
        if (raw != null && !raw.isBlank()) {
            parts.add(raw.trim());
        }
    }
}
