package com.incidentiq.ingestion.application.usecase;

import com.incidentiq.ingestion.application.command.IngestBatchLogsCommand;
import com.incidentiq.ingestion.application.command.IngestLogCommand;
import com.incidentiq.ingestion.application.port.in.IngestBatchLogsUseCase;
import com.incidentiq.ingestion.application.port.in.IngestLogUseCase;
import com.incidentiq.ingestion.application.port.out.IngestionConfigPort;
import com.incidentiq.ingestion.application.port.out.IngestionEventPublisherPort;
import com.incidentiq.ingestion.application.port.out.IngestionRateLimiterPort;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchCandidate;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchConflict;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchPersistResult;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.SinglePersistResult;
import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult.BatchItemError;
import com.incidentiq.ingestion.application.result.IngestLogResult;
import com.incidentiq.ingestion.domain.event.LogIngestedEvent;
import com.incidentiq.ingestion.domain.exception.BatchSizeExceededException;
import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;
import com.incidentiq.ingestion.domain.exception.LogPersistenceException;
import com.incidentiq.ingestion.domain.model.LogEvent;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.LogEventFactory;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import com.incidentiq.ingestion.domain.service.normalization.LogNormalizer;
import com.incidentiq.ingestion.domain.service.sanitization.LogContentFingerprinter;
import com.incidentiq.ingestion.domain.service.sanitization.LogSanitizationPolicy;
import com.incidentiq.ingestion.domain.service.sanitization.LogSanitizer;
import com.incidentiq.ingestion.domain.service.validation.LogValidationChain;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates single and batch log ingestion:
 * rate limiting -> validation -> normalization -> sanitization -> fingerprinting -> transactional JDBC persistence -> metrics.
 */
@Service
public class LogIngestionService implements IngestLogUseCase, IngestBatchLogsUseCase {

    private final LogEventRepositoryPort repository;
    private final IngestionRateLimiterPort rateLimiter;
    private final LogIngestionMetricsPort metrics;
    private final IngestionConfigPort config;
    private final IngestionEventPublisherPort eventPublisher;
    private final Clock clock;
    private final LogEventFactory eventFactory;

    public LogIngestionService(
            LogEventRepositoryPort repository,
            IngestionRateLimiterPort rateLimiter,
            LogIngestionMetricsPort metrics,
            IngestionConfigPort config,
            IngestionEventPublisherPort eventPublisher,
            Clock clock
    ) {
        this.repository = repository;
        this.rateLimiter = rateLimiter;
        this.metrics = metrics;
        this.config = config;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.eventFactory = new LogEventFactory(
                LogValidationChain.defaultChain(),
                new LogNormalizer(),
                new LogSanitizer(new LogSanitizationPolicy(config.extraSensitiveKeys())),
                new LogContentFingerprinter()
        );
    }

    @Override
    @Transactional
    public IngestLogResult ingest(IngestLogCommand command) {
        ensureIngestionEnabled();
        long startNanos = System.nanoTime();
        String outcome = "success";
        try {
            rateLimiter.acquireAndCheckServiceQuota(command.serviceId(), 1);
            try {
                metrics.recordEventsReceived("single", 1);
                Instant now = Instant.now(clock);
                IngestionValidationLimits limits = config.validationLimits();
                LogEvent event = eventFactory.create(
                        command.log(),
                        command.projectId(),
                        command.serviceId(),
                        command.environment(),
                        limits,
                        now
                );

                long dbStart = System.nanoTime();
                SinglePersistResult result = repository.insertSingle(event);
                metrics.recordDatabaseDuration("single", Duration.ofNanos(System.nanoTime() - dbStart));

                if (result.inserted()) {
                    metrics.recordEventsInserted("single", 1);
                    eventPublisher.publish(toIngestedEvent(event, result.logId(), result.ingestedAt()));
                    return new IngestLogResult(
                            event.eventId().value(),
                            result.logId(),
                            IngestLogResult.Status.INGESTED,
                            result.ingestedAt()
                    );
                }

                outcome = "duplicate";
                metrics.recordEventsDuplicate("single", 1);
                return new IngestLogResult(
                        event.eventId().value(),
                        result.logId(),
                        IngestLogResult.Status.DUPLICATE,
                        result.ingestedAt()
                );
            } finally {
                rateLimiter.releaseConcurrencySlot();
            }
        } catch (RuntimeException ex) {
            outcome = classifyFailureOutcome(ex);
            if (ex instanceof InvalidLogEventException) {
                metrics.recordEventsRejected("single", 1);
            } else if ("conflict".equals(outcome)) {
                metrics.recordEventsConflict("single", 1);
            }
            throw ex;
        } finally {
            metrics.recordRequest("single", outcome);
            metrics.recordRequestDuration("single", Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    @Override
    @Transactional
    public IngestBatchLogsResult ingestBatch(IngestBatchLogsCommand command) {
        ensureIngestionEnabled();
        long startNanos = System.nanoTime();
        String outcome = "success";
        List<RawLogInput> rawLogs = command.logs() == null ? List.of() : command.logs();
        int received = rawLogs.size();

        if (received == 0) {
            throw new InvalidLogEventException("EMPTY_BATCH", "Batch must contain at least one log event");
        }
        if (received > config.maxBatchSize()) {
            throw new BatchSizeExceededException(
                    "Batch size " + received + " exceeds maximum allowed " + config.maxBatchSize()
            );
        }

        try {
            rateLimiter.acquireAndCheckServiceQuota(command.serviceId(), received);
            try {
                metrics.recordBatchSize(received);
                metrics.recordEventsReceived("batch", received);

                Instant now = Instant.now(clock);
                IngestionValidationLimits limits = config.validationLimits();
                List<BatchItemError> errors = new ArrayList<>();
                Map<String, LogEvent> uniqueByEventId = new LinkedHashMap<>();
                List<BatchCandidate> candidates = new ArrayList<>();
                int inBatchDuplicates = 0;

                for (int i = 0; i < received; i++) {
                    RawLogInput raw = rawLogs.get(i);
                    String safeEventId = raw != null && raw.eventId() != null ? truncateEventId(raw.eventId()) : null;
                    try {
                        if (raw == null) {
                            throw new InvalidLogEventException("NULL_LOG_EVENT", "Log entry must not be null");
                        }
                        LogEvent event = eventFactory.create(
                                raw,
                                command.projectId(),
                                command.serviceId(),
                                command.environment(),
                                limits,
                                now
                        );
                        LogEvent existing = uniqueByEventId.get(event.eventId().value());
                        if (existing == null) {
                            uniqueByEventId.put(event.eventId().value(), event);
                            candidates.add(new BatchCandidate(i, event));
                        } else if (existing.contentFingerprint().equals(event.contentFingerprint())) {
                            inBatchDuplicates++;
                        } else {
                            errors.add(new BatchItemError(
                                    i,
                                    event.eventId().value(),
                                    "CONFLICTING_EVENT_ID",
                                    "Conflicting content for duplicate eventId in batch"
                            ));
                        }
                    } catch (InvalidLogEventException ex) {
                        errors.add(new BatchItemError(i, safeEventId, ex.getMachineCode(), ex.getMessage()));
                    }
                }

                int insertedCount = 0;
                int dbDuplicates = 0;
                if (!candidates.isEmpty()) {
                    long dbStart = System.nanoTime();
                    BatchPersistResult dbResult = repository.insertBatch(candidates);
                    metrics.recordDatabaseDuration("batch", Duration.ofNanos(System.nanoTime() - dbStart));
                    insertedCount = dbResult.insertedCount();
                    dbDuplicates = dbResult.duplicateCount();
                    for (BatchConflict conflict : dbResult.conflicts()) {
                        errors.add(new BatchItemError(
                                conflict.originalIndex(),
                                conflict.eventId(),
                                "CONFLICTING_EVENT_ID",
                                "Event ID already exists with different content"
                        ));
                    }
                    if (!dbResult.conflicts().isEmpty()) {
                        metrics.recordEventsConflict("batch", dbResult.conflicts().size());
                    }
                    if (!dbResult.insertedEvents().isEmpty()) {
                        List<LogIngestedEvent> outboxEvents = dbResult.insertedEvents().stream()
                                .map(inserted -> toIngestedEvent(inserted, inserted.id(), inserted.ingestedAt()))
                                .toList();
                        eventPublisher.publishBatch(outboxEvents);
                    }
                }

                errors.sort(Comparator.comparingInt(BatchItemError::index));
                int totalDuplicates = inBatchDuplicates + dbDuplicates;
                int rejected = errors.size();

                if (insertedCount > 0) {
                    metrics.recordEventsInserted("batch", insertedCount);
                }
                if (totalDuplicates > 0) {
                    metrics.recordEventsDuplicate("batch", totalDuplicates);
                }
                if (rejected > 0) {
                    metrics.recordEventsRejected("batch", rejected);
                }
                if (rejected > 0 && insertedCount == 0 && totalDuplicates == 0) {
                    outcome = "rejected";
                } else if (rejected > 0) {
                    outcome = "partial";
                }

                return new IngestBatchLogsResult(
                        command.batchId(),
                        received,
                        insertedCount,
                        totalDuplicates,
                        rejected,
                        errors
                );
            } finally {
                rateLimiter.releaseConcurrencySlot();
            }
        } catch (RuntimeException ex) {
            outcome = classifyFailureOutcome(ex);
            throw ex;
        } finally {
            metrics.recordRequest("batch", outcome);
            metrics.recordRequestDuration("batch", Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    private LogIngestedEvent toIngestedEvent(LogEvent event, java.util.UUID logId, Instant ingestedAt) {
        Map<String, Object> attrs = event.attributes().values();
        return new LogIngestedEvent(
                logId,
                event.eventId().value(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.level().name(),
                event.message(),
                event.exceptionType(),
                event.loggerName(),
                extractTopStackFrame(event.stackTrace()),
                extractStringAttr(attrs, "eventCategory", 100),
                extractStringAttr(attrs, "requestId", 128),
                extractHttpStatus(attrs),
                extractDurationMs(attrs),
                event.traceId() != null ? event.traceId().value() : null,
                event.correlationId() != null ? event.correlationId().value() : null,
                event.occurredAt(),
                ingestedAt
        );
    }

    private String extractTopStackFrame(String stackTrace) {
        if (stackTrace == null || stackTrace.isBlank()) {
            return null;
        }
        for (String line : stackTrace.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && trimmed.startsWith("at ")) {
                return trimmed.length() <= 256 ? trimmed : trimmed.substring(0, 256);
            }
        }
        return null;
    }

    private String extractStringAttr(Map<String, Object> attrs, String key, int maxLen) {
        Object val = attrs.get(key);
        if (val == null) {
            return null;
        }
        String str = String.valueOf(val).trim();
        if (str.isEmpty()) {
            return null;
        }
        return str.length() <= maxLen ? str : str.substring(0, maxLen);
    }

    private Integer extractHttpStatus(Map<String, Object> attrs) {
        Object val = attrs.get("httpStatus");
        if (val instanceof Number n) {
            int code = n.intValue();
            return (code >= 100 && code <= 599) ? code : null;
        }
        return null;
    }

    private Long extractDurationMs(Map<String, Object> attrs) {
        Object val = attrs.get("durationMs");
        if (val instanceof Number n) {
            long ms = n.longValue();
            return ms >= 0L ? ms : null;
        }
        return null;
    }

    private void ensureIngestionEnabled() {
        if (!config.isEnabled()) {
            throw new LogPersistenceException("Log ingestion is currently disabled", null);
        }
    }

    private String truncateEventId(String raw) {
        String trimmed = raw.trim();
        return trimmed.length() <= 128 ? trimmed : trimmed.substring(0, 128);
    }

    private String classifyFailureOutcome(RuntimeException ex) {
        String name = ex.getClass().getSimpleName();
        if (name.contains("Conflict")) {
            return "conflict";
        }
        if (name.contains("RateLimit")) {
            return "rate_limited";
        }
        return "error";
    }
}
