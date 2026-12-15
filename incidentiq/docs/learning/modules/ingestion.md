# ingestion

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Raw service events pass quota, validation, normalization and sanitization. New rows produce publication intent. Duplicate submissions get a prior identity.

The validation chain precedes normalization and sanitization. LogContentFingerprinter uses sanitized data. insertBatch returns inserted events and only those are mapped for publication. O(b) serialization for b bytes is distinct from uniqueness and network work. MANDATORY enqueue makes missing transaction context an error.

## Walk the boundary



[LogIngestionService](../../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java)

```java
public LogIngestionService(
@Transactional
public IngestLogResult ingest(IngestLogCommand command) {
eventPublisher.publish(toIngestedEvent(event, result.logId(), result.ingestedAt()));
return new IngestLogResult(
return new IngestLogResult(
@Transactional
public IngestBatchLogsResult ingestBatch(IngestBatchLogsCommand command) {
throw new InvalidLogEventException("EMPTY_BATCH", "Batch must contain at least one log event");
throw new BatchSizeExceededException(
throw new InvalidLogEventException("NULL_LOG_EVENT", "Log entry must not be null");
.map(inserted -> toIngestedEvent(inserted, inserted.id(), inserted.ingestedAt()))
eventPublisher.publishBatch(outboxEvents);
return new IngestBatchLogsResult(
return new LogIngestedEvent(
throw new LogPersistenceException("Log ingestion is currently disabled", null);
```



[LogEventFactory](../../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java)

```java
public LogEventFactory(
public LogEvent create(
return new LogEvent(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — project, service, common, reliability, messaging, security. Key tables touched or relied on — log_events. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[LogIngestionController](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java)

```java
@RequestMapping("/api/v1/logs/ingest")
@PostMapping
@PostMapping("/batch")
```

[LogQueryController](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogQueryController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}")
@GetMapping("/logs")
@GetMapping("/logs/{logId}")
@GetMapping("/services/{serviceId}/logs")
```

## Design review

Raw service events pass quota, validation, normalization and sanitization. What breaks if you collapse the boundary between LogIngestionService and LogEventFactory? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — The same source ID carries different content. Compare conflict and retry paths and cap batch bytes. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [IngestionWebSecuritySliceTest](../../../src/test/java/com/incidentiq/ingestion/IngestionWebSecuritySliceTest.java), [JdbcLogSearchAdapterServiceNameTest](../../../src/test/java/com/incidentiq/ingestion/JdbcLogSearchAdapterServiceNameTest.java), [LogIngestionAndQueryServiceTest](../../../src/test/java/com/incidentiq/ingestion/LogIngestionAndQueryServiceTest.java), [LogIngestionPostgresIntegrationTest](../../../src/test/java/com/incidentiq/ingestion/LogIngestionPostgresIntegrationTest.java), [LogValidationNormalizationSanitizationTest](../../../src/test/java/com/incidentiq/ingestion/LogValidationNormalizationSanitizationTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [IngestBatchLogsCommand](../../../src/main/java/com/incidentiq/ingestion/application/command/IngestBatchLogsCommand.java) · application.command.IngestBatchLogsCommand — record IngestBatchLogsCommand
- [IngestLogCommand](../../../src/main/java/com/incidentiq/ingestion/application/command/IngestLogCommand.java) · application.command.IngestLogCommand — record IngestLogCommand
- [LogCursorCodec](../../../src/main/java/com/incidentiq/ingestion/application/pipeline/LogCursorCodec.java) · application.pipeline.LogCursorCodec — encode, decode
- [GetLogUseCase](../../../src/main/java/com/incidentiq/ingestion/application/port/in/GetLogUseCase.java) · application.port.in.GetLogUseCase — interface GetLogUseCase
- [IngestBatchLogsUseCase](../../../src/main/java/com/incidentiq/ingestion/application/port/in/IngestBatchLogsUseCase.java) · application.port.in.IngestBatchLogsUseCase — interface IngestBatchLogsUseCase
- [IngestLogUseCase](../../../src/main/java/com/incidentiq/ingestion/application/port/in/IngestLogUseCase.java) · application.port.in.IngestLogUseCase — interface IngestLogUseCase
- [LogHistoryQueryPort](../../../src/main/java/com/incidentiq/ingestion/application/port/in/LogHistoryQueryPort.java) · application.port.in.LogHistoryQueryPort — interface LogHistoryQueryPort
- [SearchLogsUseCase](../../../src/main/java/com/incidentiq/ingestion/application/port/in/SearchLogsUseCase.java) · application.port.in.SearchLogsUseCase — interface SearchLogsUseCase
- [IngestionConfigPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/IngestionConfigPort.java) · application.port.out.IngestionConfigPort — interface IngestionConfigPort
- [IngestionEventPublisherPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/IngestionEventPublisherPort.java) · application.port.out.IngestionEventPublisherPort — interface IngestionEventPublisherPort
- [IngestionRateLimiterPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/IngestionRateLimiterPort.java) · application.port.out.IngestionRateLimiterPort — interface IngestionRateLimiterPort
- [LogEventRepositoryPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/LogEventRepositoryPort.java) · application.port.out.LogEventRepositoryPort — interface LogEventRepositoryPort
- [LogIngestionMetricsPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/LogIngestionMetricsPort.java) · application.port.out.LogIngestionMetricsPort — interface LogIngestionMetricsPort
- [LogSearchPort](../../../src/main/java/com/incidentiq/ingestion/application/port/out/LogSearchPort.java) · application.port.out.LogSearchPort — interface LogSearchPort
- [SearchLogsQuery](../../../src/main/java/com/incidentiq/ingestion/application/query/SearchLogsQuery.java) · application.query.SearchLogsQuery — record SearchLogsQuery
- [CursorPageResult](../../../src/main/java/com/incidentiq/ingestion/application/result/CursorPageResult.java) · application.result.CursorPageResult — record CursorPageResult
- [IngestBatchLogsResult](../../../src/main/java/com/incidentiq/ingestion/application/result/IngestBatchLogsResult.java) · application.result.IngestBatchLogsResult — BatchItemError
- [IngestLogResult](../../../src/main/java/com/incidentiq/ingestion/application/result/IngestLogResult.java) · application.result.IngestLogResult — record IngestLogResult
- [LogDetailResult](../../../src/main/java/com/incidentiq/ingestion/application/result/LogDetailResult.java) · application.result.LogDetailResult — record LogDetailResult
- [LogSummaryResult](../../../src/main/java/com/incidentiq/ingestion/application/result/LogSummaryResult.java) · application.result.LogSummaryResult — record LogSummaryResult
- [LogIngestionService](../../../src/main/java/com/incidentiq/ingestion/application/usecase/LogIngestionService.java) · application.usecase.LogIngestionService — ingest, ingestBatch
- [LogQueryService](../../../src/main/java/com/incidentiq/ingestion/application/usecase/LogQueryService.java) · application.usecase.LogQueryService — search, getLog
- [LogEventIngested](../../../src/main/java/com/incidentiq/ingestion/domain/event/LogEventIngested.java) · domain.event.LogEventIngested — record LogEventIngested
- [LogIngestedEvent](../../../src/main/java/com/incidentiq/ingestion/domain/event/LogIngestedEvent.java) · domain.event.LogIngestedEvent — record LogIngestedEvent
- [BatchSizeExceededException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/BatchSizeExceededException.java) · domain.exception.BatchSizeExceededException — class BatchSizeExceededException
- [IngestionRateLimitExceededException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/IngestionRateLimitExceededException.java) · domain.exception.IngestionRateLimitExceededException — class IngestionRateLimitExceededException
- [InvalidLogEventException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/InvalidLogEventException.java) · domain.exception.InvalidLogEventException — getMachineCode
- [InvalidLogLevelException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/InvalidLogLevelException.java) · domain.exception.InvalidLogLevelException — class InvalidLogLevelException
- [InvalidLogQueryException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/InvalidLogQueryException.java) · domain.exception.InvalidLogQueryException — class InvalidLogQueryException
- [InvalidLogTimestampException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/InvalidLogTimestampException.java) · domain.exception.InvalidLogTimestampException — class InvalidLogTimestampException
- [InvalidTraceContextException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/InvalidTraceContextException.java) · domain.exception.InvalidTraceContextException — class InvalidTraceContextException
- [LogEventConflictException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/LogEventConflictException.java) · domain.exception.LogEventConflictException — class LogEventConflictException
- [LogNotFoundException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/LogNotFoundException.java) · domain.exception.LogNotFoundException — class LogNotFoundException
- [LogPayloadTooLargeException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/LogPayloadTooLargeException.java) · domain.exception.LogPayloadTooLargeException — class LogPayloadTooLargeException
- [LogPersistenceException](../../../src/main/java/com/incidentiq/ingestion/domain/exception/LogPersistenceException.java) · domain.exception.LogPersistenceException — class LogPersistenceException
- [CorrelationId](../../../src/main/java/com/incidentiq/ingestion/domain/model/CorrelationId.java) · domain.model.CorrelationId — ofNullable, toString
- [EventId](../../../src/main/java/com/incidentiq/messaging/domain/model/EventId.java) · domain.model.EventId — random, of, fromString, toString
- [LogAttributes](../../../src/main/java/com/incidentiq/ingestion/domain/model/LogAttributes.java) · domain.model.LogAttributes — of
- [LogEvent](../../../src/main/java/com/incidentiq/ingestion/domain/model/LogEvent.java) · domain.model.LogEvent — record LogEvent
- [LogLevel](../../../src/main/java/com/incidentiq/ingestion/domain/model/LogLevel.java) · domain.model.LogLevel — fromString
- [SpanId](../../../src/main/java/com/incidentiq/ingestion/domain/model/SpanId.java) · domain.model.SpanId — ofNullable, toString
- [TraceId](../../../src/main/java/com/incidentiq/ingestion/domain/model/TraceId.java) · domain.model.TraceId — ofNullable, toString
- [IngestionValidationLimits](../../../src/main/java/com/incidentiq/ingestion/domain/service/IngestionValidationLimits.java) · domain.service.IngestionValidationLimits — defaults
- [LogEventFactory](../../../src/main/java/com/incidentiq/ingestion/domain/service/LogEventFactory.java) · domain.service.LogEventFactory — create
- [RawLogInput](../../../src/main/java/com/incidentiq/ingestion/domain/service/RawLogInput.java) · domain.service.RawLogInput — record RawLogInput
- [LogNormalizer](../../../src/main/java/com/incidentiq/ingestion/domain/service/normalization/LogNormalizer.java) · domain.service.normalization.LogNormalizer — normalize, NormalizedLog
- [LogContentFingerprinter](../../../src/main/java/com/incidentiq/ingestion/domain/service/sanitization/LogContentFingerprinter.java) · domain.service.sanitization.LogContentFingerprinter — fingerprint
- [LogSanitizationPolicy](../../../src/main/java/com/incidentiq/ingestion/domain/service/sanitization/LogSanitizationPolicy.java) · domain.service.sanitization.LogSanitizationPolicy — defaults, isSensitiveKey
- [LogSanitizer](../../../src/main/java/com/incidentiq/ingestion/domain/service/sanitization/LogSanitizer.java) · domain.service.sanitization.LogSanitizer — sanitize, sanitizeText
- [AttributesValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/AttributesValidator.java) · domain.service.validation.AttributesValidator — validate
- [EventIdValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/EventIdValidator.java) · domain.service.validation.EventIdValidator — validate
- [LogLevelValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogLevelValidator.java) · domain.service.validation.LogLevelValidator — validate
- [LogValidationChain](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationChain.java) · domain.service.validation.LogValidationChain — defaultChain, validate
- [LogValidationRule](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/LogValidationRule.java) · domain.service.validation.LogValidationRule — interface LogValidationRule
- [MessageValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/MessageValidator.java) · domain.service.validation.MessageValidator — validate
- [StackTraceValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/StackTraceValidator.java) · domain.service.validation.StackTraceValidator — validate
- [TimestampValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/TimestampValidator.java) · domain.service.validation.TimestampValidator — validate, parse
- [TraceContextValidator](../../../src/main/java/com/incidentiq/ingestion/domain/service/validation/TraceContextValidator.java) · domain.service.validation.TraceContextValidator — validate
- [DistributedIngestionRateLimiterAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/config/DistributedIngestionRateLimiterAdapter.java) · infrastructure.config.DistributedIngestionRateLimiterAdapter — acquireAndCheckServiceQuota, releaseConcurrencySlot
- [InMemoryIngestionRateLimiter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/config/InMemoryIngestionRateLimiter.java) · infrastructure.config.InMemoryIngestionRateLimiter — acquireAndCheckServiceQuota, releaseConcurrencySlot
- [IngestionConfigAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/config/IngestionConfigAdapter.java) · infrastructure.config.IngestionConfigAdapter — isEnabled, maxBatchSize, validationLimits, extraSensitiveKeys, maxKeywordSearchRange
- [IngestionProperties](../../../src/main/java/com/incidentiq/ingestion/infrastructure/config/IngestionProperties.java) · infrastructure.config.IngestionProperties — isEnabled, setEnabled, getMaxBatchSize, setMaxBatchSize, getMaxPayloadBytes, setMaxPayloadBytes, getMaxMessageLength, setMaxMessageLength, getMaxStackTraceLength, setMaxStackTraceLength
- [OutboxIngestionEventPublisherAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/messaging/OutboxIngestionEventPublisherAdapter.java) · infrastructure.messaging.OutboxIngestionEventPublisherAdapter — publish, publishBatch
- [MicrometerLogIngestionMetricsAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/metrics/MicrometerLogIngestionMetricsAdapter.java) · infrastructure.metrics.MicrometerLogIngestionMetricsAdapter — recordRequest, recordEventsReceived, recordEventsInserted, recordEventsRejected, recordEventsDuplicate, recordEventsConflict, recordAuthenticationFailure, recordRateLimitRejection, recordRequestDuration, recordDatabaseDuration
- [JdbcLogEventRepositoryAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcLogEventRepositoryAdapter — insertSingle, insertBatch, deleteOlderThanBatch
- [JdbcLogSearchAdapter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogSearchAdapter.java) · infrastructure.persistence.adapter.JdbcLogSearchAdapter — search, findByIdAndProjectId, findBoundedLogsForSimulation, findSanitizedLogsByIds, findRecentRelevantLogsForAnalysis
- [LogRetentionScheduler](../../../src/main/java/com/incidentiq/ingestion/infrastructure/retention/LogRetentionScheduler.java) · infrastructure.retention.LogRetentionScheduler — runCleanup
- [LogRetentionService](../../../src/main/java/com/incidentiq/ingestion/infrastructure/retention/LogRetentionService.java) · infrastructure.retention.LogRetentionService — purgeExpiredLogs, RetentionRunResult
- [LogIngestionController](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogIngestionController.java) · infrastructure.web.controller.LogIngestionController — ingestSingle, ingestBatch
- [LogQueryController](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/controller/LogQueryController.java) · infrastructure.web.controller.LogQueryController — searchProjectLogs, getLogDetail, searchServiceLogs
- [IngestBatchLogsRequest](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/request/IngestBatchLogsRequest.java) · infrastructure.web.dto.request.IngestBatchLogsRequest — toString
- [IngestLogRequest](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/request/IngestLogRequest.java) · infrastructure.web.dto.request.IngestLogRequest — toString
- [IngestBatchLogsResponse](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/response/IngestBatchLogsResponse.java) · infrastructure.web.dto.response.IngestBatchLogsResponse — from
- [IngestLogResponse](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/response/IngestLogResponse.java) · infrastructure.web.dto.response.IngestLogResponse — from
- [LogCursorPageResponse](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/response/LogCursorPageResponse.java) · infrastructure.web.dto.response.LogCursorPageResponse — from
- [LogDetailResponse](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/response/LogDetailResponse.java) · infrastructure.web.dto.response.LogDetailResponse — from
- [LogSummaryResponse](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/dto/response/LogSummaryResponse.java) · infrastructure.web.dto.response.LogSummaryResponse — from
- [IngestionPayloadSizeFilter](../../../src/main/java/com/incidentiq/ingestion/infrastructure/web/filter/IngestionPayloadSizeFilter.java) · infrastructure.web.filter.IngestionPayloadSizeFilter — shouldNotFilter, doFilterInternal, getInputStream, read, isFinished, isReady, setReadListener, getReader
