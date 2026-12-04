package com.incidentiq.ingestion.application.usecase;

import com.incidentiq.ingestion.application.pipeline.LogCursorCodec;
import com.incidentiq.ingestion.application.port.in.GetLogUseCase;
import com.incidentiq.ingestion.application.port.in.SearchLogsUseCase;
import com.incidentiq.ingestion.application.port.out.IngestionConfigPort;
import com.incidentiq.ingestion.application.port.out.LogSearchPort;
import com.incidentiq.ingestion.application.port.out.LogSearchPort.DecodedCursor;
import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.domain.exception.InvalidLogQueryException;
import com.incidentiq.ingestion.domain.exception.LogNotFoundException;
import com.incidentiq.ingestion.domain.model.CorrelationId;
import com.incidentiq.ingestion.domain.model.TraceId;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authorized log retrieval and search service enforcing project RBAC, service-to-project
 * ownership, bounded keyword search windows, and validated keyset cursors.
 */
@Service
public class LogQueryService implements SearchLogsUseCase, GetLogUseCase {

    public static final int DEFAULT_LIMIT = 50;
    public static final int MAX_LIMIT = 200;

    private final ProjectAccessPort projectAccessPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final LogSearchPort logSearchPort;
    private final IngestionConfigPort config;
    private final Clock clock;

    public LogQueryService(
            ProjectAccessPort projectAccessPort,
            ServiceDirectoryPort serviceDirectoryPort,
            LogSearchPort logSearchPort,
            IngestionConfigPort config,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.logSearchPort = logSearchPort;
        this.config = config;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CursorPageResult<LogSummaryResult> search(SearchLogsQuery query) {
        projectAccessPort.requireAccess(query.projectId(), query.actingUserId(), ProjectPermission.VIEW_SERVICES);

        if (query.serviceId() != null
                && !serviceDirectoryPort.existsInProject(query.projectId(), query.serviceId())) {
            throw new LogNotFoundException("Service not found in project");
        }

        if (query.traceId() != null && !query.traceId().isBlank()) {
            TraceId.ofNullable(query.traceId());
        }
        if (query.correlationId() != null && !query.correlationId().isBlank()) {
            CorrelationId.ofNullable(query.correlationId());
        }

        Instant startTime = query.startTime();
        Instant endTime = query.endTime();
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new InvalidLogQueryException("startTime must not be after endTime");
        }

        boolean hasKeyword = query.messageKeyword() != null && !query.messageKeyword().isBlank();
        if (hasKeyword) {
            Duration maxRange = config.maxKeywordSearchRange();
            if (startTime == null || endTime == null) {
                Instant now = Instant.now(clock);
                endTime = endTime != null ? endTime : now;
                startTime = startTime != null ? startTime : endTime.minus(maxRange);
            }
            if (Duration.between(startTime, endTime).compareTo(maxRange) > 0) {
                throw new InvalidLogQueryException(
                        "Keyword searches require a bounded time range of at most " + maxRange.toDays() + " days"
                );
            }
        }

        int safeLimit = query.limit() <= 0 ? DEFAULT_LIMIT : Math.min(query.limit(), MAX_LIMIT);
        DecodedCursor cursor = LogCursorCodec.decode(query.cursor());

        SearchLogsQuery normalizedQuery = new SearchLogsQuery(
                query.projectId(),
                query.actingUserId(),
                query.serviceId(),
                query.level(),
                query.environment(),
                startTime,
                endTime,
                query.traceId() == null || query.traceId().isBlank() ? null : query.traceId().trim().toLowerCase(),
                query.correlationId() == null || query.correlationId().isBlank() ? null : query.correlationId().trim(),
                hasKeyword ? query.messageKeyword().trim() : null,
                query.cursor(),
                safeLimit
        );

        CursorPageResult<LogSummaryResult> rawPage = logSearchPort.search(normalizedQuery, cursor);
        Set<UUID> serviceIds = rawPage.items().stream()
                .map(LogSummaryResult::serviceId)
                .collect(Collectors.toSet());
        Map<UUID, String> serviceNames = serviceDirectoryPort.findServiceNamesByProjectId(
                query.projectId(), serviceIds
        );

        List<LogSummaryResult> hydrated = rawPage.items().stream()
                .map(item -> new LogSummaryResult(
                        item.id(),
                        item.eventId(),
                        item.serviceId(),
                        serviceNames.getOrDefault(item.serviceId(), "Unknown Service"),
                        item.environment(),
                        item.level(),
                        item.message(),
                        item.traceId(),
                        item.correlationId(),
                        item.exceptionType(),
                        item.occurredAt(),
                        item.ingestedAt()
                ))
                .toList();

        return new CursorPageResult<>(hydrated, rawPage.nextCursor(), rawPage.hasMore());
    }

    @Override
    @Transactional(readOnly = true)
    public LogDetailResult getLog(UUID projectId, UUID logId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_SERVICES);
        LogDetailResult detail = logSearchPort.findByIdAndProjectId(logId, projectId)
                .orElseThrow(() -> new LogNotFoundException("Log event not found"));

        Map<UUID, String> names = serviceDirectoryPort.findServiceNamesByProjectId(
                projectId, List.of(detail.serviceId())
        );
        return new LogDetailResult(
                detail.id(),
                detail.eventId(),
                detail.projectId(),
                detail.serviceId(),
                names.getOrDefault(detail.serviceId(), "Unknown Service"),
                detail.environment(),
                detail.level(),
                detail.message(),
                detail.loggerName(),
                detail.threadName(),
                detail.traceId(),
                detail.spanId(),
                detail.correlationId(),
                detail.exceptionType(),
                detail.stackTrace(),
                detail.attributes(),
                detail.serviceVersion(),
                detail.occurredAt(),
                detail.ingestedAt()
        );
    }
}
