package com.incidentiq.ingestion.domain.service.normalization;

import com.incidentiq.ingestion.domain.model.CorrelationId;
import com.incidentiq.ingestion.domain.model.EventId;
import com.incidentiq.ingestion.domain.model.LogAttributes;
import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.domain.model.SpanId;
import com.incidentiq.ingestion.domain.model.TraceId;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import com.incidentiq.ingestion.domain.service.validation.TimestampValidator;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Normalizes validated log inputs into canonical structures while preserving human-readable
 * log message casing and stripping reserved server-authoritative fields from attributes.
 */
public class LogNormalizer {

    private static final Set<String> RESERVED_ATTRIBUTE_KEYS = Set.of(
            "id", "eventid", "projectid", "serviceid", "environment", "ingestedat"
    );

    public NormalizedLog normalize(RawLogInput input) {
        Map<String, Object> cleanedAttributes = new LinkedHashMap<>();
        if (input.attributes() != null) {
            for (Map.Entry<String, Object> entry : input.attributes().entrySet()) {
                String trimmedKey = entry.getKey().trim();
                if (!RESERVED_ATTRIBUTE_KEYS.contains(trimmedKey.toLowerCase(Locale.ROOT))) {
                    cleanedAttributes.put(trimmedKey, entry.getValue());
                }
            }
        }

        return new NormalizedLog(
                EventId.of(input.eventId()),
                LogLevel.fromString(input.level()),
                input.message().trim(),
                trimToNull(input.loggerName()),
                trimToNull(input.threadName()),
                TraceId.ofNullable(input.traceId()),
                SpanId.ofNullable(input.spanId()),
                CorrelationId.ofNullable(input.correlationId()),
                trimToNull(input.exceptionType()),
                input.stackTrace(),
                LogAttributes.of(cleanedAttributes),
                trimToNull(input.serviceVersion()),
                TimestampValidator.parse(input.occurredAt())
        );
    }

    private String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record NormalizedLog(
            EventId eventId,
            LogLevel level,
            String message,
            String loggerName,
            String threadName,
            TraceId traceId,
            SpanId spanId,
            CorrelationId correlationId,
            String exceptionType,
            String stackTrace,
            LogAttributes attributes,
            String serviceVersion,
            Instant occurredAt
    ) {
    }
}
