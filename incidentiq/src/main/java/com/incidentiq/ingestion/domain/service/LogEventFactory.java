package com.incidentiq.ingestion.domain.service;

import com.incidentiq.ingestion.domain.model.LogEvent;
import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer;
import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer.NormalizedLog;
import com.incidentiq.ingestion.domain.service.sanitization.LogContentFingerprinter;
import com.incidentiq.ingestion.domain.service.sanitization.LogSanitizer;
import com.incidentiq.ingestion.domain.service.validation.LogValidationChain;
import java.time.Instant;
import java.util.UUID;

/**
 * Domain factory coordinating validation, normalization, sanitization, and fingerprinting
 * to construct an immutable {@link LogEvent}.
 */
public class LogEventFactory {

    private final LogValidationChain validationChain;
    private final LogNormalizer normalizer;
    private final LogSanitizer sanitizer;
    private final LogContentFingerprinter fingerprinter;

    public LogEventFactory(
            LogValidationChain validationChain,
            LogNormalizer normalizer,
            LogSanitizer sanitizer,
            LogContentFingerprinter fingerprinter
    ) {
        this.validationChain = validationChain;
        this.normalizer = normalizer;
        this.sanitizer = sanitizer;
        this.fingerprinter = fingerprinter;
    }

    public LogEvent create(
            RawLogInput raw,
            UUID projectId,
            UUID serviceId,
            String environment,
            IngestionValidationLimits limits,
            Instant ingestedAt
    ) {
        validationChain.validate(raw, limits, ingestedAt);
        NormalizedLog normalized = normalizer.normalize(raw);
        NormalizedLog sanitized = sanitizer.sanitize(normalized);
        String fingerprint = fingerprinter.fingerprint(serviceId, sanitized);

        return new LogEvent(
                UUID.randomUUID(),
                sanitized.eventId(),
                projectId,
                serviceId,
                environment,
                sanitized.level(),
                sanitized.message(),
                sanitized.loggerName(),
                sanitized.threadName(),
                sanitized.traceId(),
                sanitized.spanId(),
                sanitized.correlationId(),
                sanitized.exceptionType(),
                sanitized.stackTrace(),
                sanitized.attributes(),
                sanitized.serviceVersion(),
                fingerprint,
                sanitized.occurredAt(),
                ingestedAt
        );
    }
}
