package com.incidentiq.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.ingestion.application.command.IngestBatchLogsCommand;
import com.incidentiq.ingestion.application.command.IngestLogCommand;
import com.incidentiq.ingestion.application.pipeline.LogCursorCodec;
import com.incidentiq.ingestion.application.port.out.IngestionEventPublisherPort;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchCandidate;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchConflict;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.BatchPersistResult;
import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort.SinglePersistResult;
import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import com.incidentiq.ingestion.application.port.out.LogSearchPort;
import com.incidentiq.ingestion.application.port.out.LogSearchPort.DecodedCursor;
import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;
import com.incidentiq.ingestion.application.result.IngestLogResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.application.usecase.LogIngestionService;
import com.incidentiq.ingestion.application.usecase.LogQueryService;
import com.incidentiq.ingestion.domain.exception.BatchSizeExceededException;
import com.incidentiq.ingestion.domain.exception.IngestionRateLimitExceededException;
import com.incidentiq.ingestion.domain.exception.InvalidLogQueryException;
import com.incidentiq.ingestion.domain.exception.LogEventConflictException;
import com.incidentiq.ingestion.domain.exception.LogNotFoundException;
import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import com.incidentiq.ingestion.infrastructure.config.InMemoryIngestionRateLimiter;
import com.incidentiq.ingestion.infrastructure.config.IngestionConfigAdapter;
import com.incidentiq.ingestion.infrastructure.config.IngestionProperties;
import com.incidentiq.ingestion.infrastructure.metrics.MicrometerLogIngestionMetricsAdapter;
import com.incidentiq.ingestion.infrastructure.retention.LogRetentionService;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class LogIngestionAndQueryServiceTest {

    private static final UUID PROJECT_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID SERVICE_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID USER_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T15:00:00Z");

    private Clock fixedClock;
    private IngestionProperties properties;
    private SimpleMeterRegistry meterRegistry;
    private LogIngestionMetricsPort metrics;
    private InMemoryIngestionRateLimiter rateLimiter;
    private LogEventRepositoryPort repository;
    private IngestionEventPublisherPort eventPublisher;
    private LogIngestionService ingestionService;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        properties = new IngestionProperties();
        meterRegistry = new SimpleMeterRegistry();
        metrics = new MicrometerLogIngestionMetricsAdapter(meterRegistry);
        rateLimiter = new InMemoryIngestionRateLimiter(properties, metrics, fixedClock);
        repository = mock(LogEventRepositoryPort.class);
        eventPublisher = mock(IngestionEventPublisherPort.class);
        ingestionService = new LogIngestionService(
                repository,
                rateLimiter,
                metrics,
                new IngestionConfigAdapter(properties),
                eventPublisher,
                fixedClock
        );
    }

    @Test
    void ingestSingleHandlesNewDuplicateAndConflictOutcomes() {
        UUID persistedId = UUID.randomUUID();
        when(repository.insertSingle(any()))
                .thenReturn(new SinglePersistResult(true, persistedId, FIXED_NOW))
                .thenReturn(new SinglePersistResult(false, persistedId, FIXED_NOW))
                .thenThrow(new LogEventConflictException("Conflict"));

        RawLogInput input = validRaw("evt-single-1", "Payment failed");

        IngestLogResult first = ingestionService.ingest(new IngestLogCommand(PROJECT_ID, SERVICE_ID, "PROD", input));
        assertThat(first.status()).isEqualTo(IngestLogResult.Status.INGESTED);
        assertThat(first.logId()).isEqualTo(persistedId);

        IngestLogResult duplicate = ingestionService.ingest(new IngestLogCommand(PROJECT_ID, SERVICE_ID, "PROD", input));
        assertThat(duplicate.status()).isEqualTo(IngestLogResult.Status.DUPLICATE);

        assertThatThrownBy(() -> ingestionService.ingest(new IngestLogCommand(PROJECT_ID, SERVICE_ID, "PROD", input)))
                .isInstanceOf(LogEventConflictException.class);

        verify(eventPublisher).publish(any());
        assertThat(meterRegistry.get("incidentiq.ingestion.events.inserted").counter().count()).isEqualTo(1.0);
        assertThat(meterRegistry.get("incidentiq.ingestion.events.duplicate").counter().count()).isEqualTo(1.0);
        assertThat(meterRegistry.get("incidentiq.ingestion.events.conflict").counter().count()).isEqualTo(1.0);
    }

    @Test
    void ingestBatchSupportsPartialAcceptanceDuplicatesAndConflicts() {
        RawLogInput valid1 = validRaw("evt-b-1", "First event");
        RawLogInput invalid = new RawLogInput("evt-b-bad", "UNKNOWN", "Bad level", null, null, null, null, null, null, null, null, FIXED_NOW.toString(), Map.of());
        RawLogInput inBatchDup = validRaw("evt-b-1", "First event");
        RawLogInput inBatchConflict = validRaw("evt-b-1", "Tampered content");
        RawLogInput dbConflict = validRaw("evt-b-2", "DB conflict candidate");

        when(repository.insertBatch(any())).thenReturn(
                new BatchPersistResult(1, 0, List.of(new BatchConflict(4, "evt-b-2")))
        );

        IngestBatchLogsResult result = ingestionService.ingestBatch(new IngestBatchLogsCommand(
                PROJECT_ID, SERVICE_ID, "PROD", "batch-01",
                List.of(valid1, invalid, inBatchDup, inBatchConflict, dbConflict)
        ));

        assertThat(result.received()).isEqualTo(5);
        assertThat(result.inserted()).isEqualTo(1);
        assertThat(result.duplicates()).isEqualTo(1);
        assertThat(result.rejected()).isEqualTo(3);
        assertThat(result.errors()).extracting(IngestBatchLogsResult.BatchItemError::index)
                .containsExactly(1, 3, 4);
        assertThat(result.errors()).extracting(IngestBatchLogsResult.BatchItemError::code)
                .containsExactly("INVALID_LOG_LEVEL", "CONFLICTING_EVENT_ID", "CONFLICTING_EVENT_ID");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BatchCandidate>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).insertBatch(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
    }

    @Test
    void ingestBatchRejectsOversizedBatchWithoutPersisting() {
        properties.setMaxBatchSize(2);
        List<RawLogInput> oversized = List.of(
                validRaw("e-1", "1"), validRaw("e-2", "2"), validRaw("e-3", "3")
        );

        assertThatThrownBy(() -> ingestionService.ingestBatch(
                new IngestBatchLogsCommand(PROJECT_ID, SERVICE_ID, "PROD", "b-big", oversized)
        )).isInstanceOf(BatchSizeExceededException.class);

        verify(repository, never()).insertBatch(any());
    }

    @Test
    void rateLimiterEnforcesRequestAndConcurrencyQuotasPerServiceId() {
        properties.getRateLimit().setRequestsPerMinute(2);
        properties.getRateLimit().setEventsPerMinute(10);
        properties.getRateLimit().setMaxConcurrentRequests(1);
        InMemoryIngestionRateLimiter strictLimiter = new InMemoryIngestionRateLimiter(properties, metrics, fixedClock);

        // Concurrency cap = 1
        strictLimiter.acquireAndCheckServiceQuota(SERVICE_ID, 1);
        UUID secondService = UUID.randomUUID();
        assertThatThrownBy(() -> strictLimiter.acquireAndCheckServiceQuota(secondService, 1))
                .isInstanceOf(IngestionRateLimitExceededException.class)
                .hasMessageContaining("concurrency");
        strictLimiter.releaseConcurrencySlot();

        // Request cap = 2 per service
        strictLimiter.acquireAndCheckServiceQuota(SERVICE_ID, 1);
        strictLimiter.releaseConcurrencySlot();
        assertThatThrownBy(() -> strictLimiter.acquireAndCheckServiceQuota(SERVICE_ID, 1))
                .isInstanceOf(IngestionRateLimitExceededException.class)
                .hasMessageContaining("request rate limit");

        // Second service has independent request quota
        strictLimiter.acquireAndCheckServiceQuota(secondService, 1);
        strictLimiter.releaseConcurrencySlot();
    }

    @Test
    void rateLimiterRejectsExcessEventVolumeAcrossRequests() {
        properties.getRateLimit().setRequestsPerMinute(100);
        properties.getRateLimit().setEventsPerMinute(5);
        InMemoryIngestionRateLimiter limiter = new InMemoryIngestionRateLimiter(properties, metrics, fixedClock);

        limiter.acquireAndCheckServiceQuota(SERVICE_ID, 4);
        limiter.releaseConcurrencySlot();

        assertThatThrownBy(() -> limiter.acquireAndCheckServiceQuota(SERVICE_ID, 2))
                .isInstanceOf(IngestionRateLimitExceededException.class)
                .hasMessageContaining("event rate limit");
        assertThat(meterRegistry.get("incidentiq.ingestion.rate_limit.rejections").counter().count()).isEqualTo(1.0);
    }

    @Test
    void cursorCodecRoundTripsAndRejectsTamperedCursors() {
        UUID id = UUID.randomUUID();
        String encoded = LogCursorCodec.encode(FIXED_NOW, id);
        DecodedCursor decoded = LogCursorCodec.decode(encoded);
        assertThat(decoded).isEqualTo(new DecodedCursor(FIXED_NOW, id));
        assertThat(LogCursorCodec.decode(null)).isNull();

        assertThatThrownBy(() -> LogCursorCodec.decode("not-base64!!!"))
                .isInstanceOf(InvalidLogQueryException.class);
    }

    @Test
    void logQueryServiceEnforcesProjectAccessServiceOwnershipAndBoundedKeywordSearch() {
        ProjectAccessPort projectAccessPort = mock(ProjectAccessPort.class);
        ServiceDirectoryPort serviceDirectoryPort = mock(ServiceDirectoryPort.class);
        LogSearchPort logSearchPort = mock(LogSearchPort.class);

        LogQueryService queryService = new LogQueryService(
                projectAccessPort, serviceDirectoryPort, logSearchPort, new IngestionConfigAdapter(properties), fixedClock
        );

        UUID foreignService = UUID.randomUUID();
        when(serviceDirectoryPort.existsInProject(PROJECT_ID, foreignService)).thenReturn(false);

        assertThatThrownBy(() -> queryService.search(new SearchLogsQuery(
                PROJECT_ID, USER_ID, foreignService, null, null, null, null, null, null, null, null, 20
        ))).isInstanceOf(LogNotFoundException.class);
        verify(projectAccessPort).requireAccess(PROJECT_ID, USER_ID, ProjectPermission.VIEW_SERVICES);

        SearchLogsQuery tooWideKeyword = new SearchLogsQuery(
                PROJECT_ID, USER_ID, null, LogLevel.ERROR, null,
                FIXED_NOW.minus(Duration.ofDays(15)), FIXED_NOW,
                null, null, "timeout", null, 20
        );
        assertThatThrownBy(() -> queryService.search(tooWideKeyword))
                .isInstanceOf(InvalidLogQueryException.class);

        UUID logId = UUID.randomUUID();
        when(logSearchPort.search(any(), any())).thenReturn(new CursorPageResult<>(
                List.of(new LogSummaryResult(
                        logId, "evt-1", SERVICE_ID, null, "PROD", LogLevel.ERROR,
                        "DB timeout", null, null, "TimeoutException", FIXED_NOW, FIXED_NOW
                )),
                "next-cursor",
                true
        ));
        when(serviceDirectoryPort.findServiceNamesByProjectId(eq(PROJECT_ID), any()))
                .thenReturn(Map.of(SERVICE_ID, "orders-api"));

        CursorPageResult<LogSummaryResult> page = queryService.search(new SearchLogsQuery(
                PROJECT_ID, USER_ID, null, LogLevel.ERROR, "PROD",
                null, null, null, null, "timeout", null, 500
        ));

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().serviceName()).isEqualTo("orders-api");
        verify(logSearchPort).search(any(), eq(null));

        when(logSearchPort.findByIdAndProjectId(logId, PROJECT_ID)).thenReturn(Optional.of(new LogDetailResult(
                logId, "evt-1", PROJECT_ID, SERVICE_ID, null, "PROD", LogLevel.ERROR,
                "DB timeout", "com.orders.Repo", "main", null, null, null, null, null, Map.of(), "1.0.0", FIXED_NOW, FIXED_NOW
        )));
        LogDetailResult detail = queryService.getLog(PROJECT_ID, logId, USER_ID);
        assertThat(detail.serviceName()).isEqualTo("orders-api");
    }

    @Test
    void retentionServiceDeletesBoundedBatchesAndRecordsMetric() {
        properties.getRetention().setDuration(Duration.ofDays(30));
        properties.getRetention().setDeleteBatchSize(100);

        TransactionTemplate txTemplate = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                TransactionStatus status = new SimpleTransactionStatus();
                return action.doInTransaction(status);
            }
        };

        AtomicInteger callCount = new AtomicInteger(0);
        when(repository.deleteOlderThanBatch(eq(FIXED_NOW.minus(Duration.ofDays(30))), eq(100)))
                .thenAnswer(inv -> callCount.incrementAndGet() == 1 ? 100 : 25);

        LogRetentionService retentionService = new LogRetentionService(
                repository, metrics, properties, txTemplate, fixedClock
        );

        LogRetentionService.RetentionRunResult result = retentionService.purgeExpiredLogs();

        assertThat(result.skippedOverlap()).isFalse();
        assertThat(result.deletedCount()).isEqualTo(125L);
        assertThat(meterRegistry.get("incidentiq.ingestion.retention.deleted").counter().count()).isEqualTo(125.0);
        verify(repository, org.mockito.Mockito.times(2))
                .deleteOlderThanBatch(eq(FIXED_NOW.minus(Duration.ofDays(30))), eq(100));
        verify(repository, org.mockito.Mockito.atLeastOnce()).deleteOlderThanBatch(any(), anyInt());
    }

    private RawLogInput validRaw(String eventId, String message) {
        return new RawLogInput(
                eventId, "ERROR", message, null, null, null, null, null, null, null, "1.0.0", FIXED_NOW.toString(), Map.of()
        );
    }
}
