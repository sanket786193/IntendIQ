package com.incidentiq.ingestion.infrastructure.persistence.adapter;

import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort;
import com.incidentiq.ingestion.domain.exception.LogEventConflictException;
import com.incidentiq.ingestion.domain.exception.LogPersistenceException;
import com.incidentiq.ingestion.domain.model.LogEvent;
import com.incidentiq.ingestion.infrastructure.config.IngestionProperties;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * High-throughput PostgreSQL persistence adapter using parameterized Spring JDBC multi-row
 * {@code INSERT ... ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id}
 * in bounded chunks to avoid per-row transactions and entity overhead.
 */
@Component
public class JdbcLogEventRepositoryAdapter implements LogEventRepositoryPort {

    private static final String SINGLE_INSERT_SQL = """
            INSERT INTO log_events (
                id, event_id, project_id, service_id, environment, level, message,
                logger_name, thread_name, trace_id, span_id, correlation_id,
                exception_type, stack_trace, attributes, service_version,
                content_fingerprint, occurred_at, ingested_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)
            ON CONFLICT (service_id, event_id) DO NOTHING
            RETURNING id
            """;

    private static final String EXISTING_SINGLE_SQL = """
            SELECT id, content_fingerprint, ingested_at
            FROM log_events
            WHERE service_id = ? AND event_id = ?
            """;

    private static final String EXISTING_BATCH_SQL = """
            SELECT event_id, content_fingerprint
            FROM log_events
            WHERE service_id = :serviceId AND event_id IN (:eventIds)
            """;

    private static final String RETENTION_DELETE_SQL = """
            DELETE FROM log_events
            WHERE id IN (
                SELECT id FROM log_events
                WHERE ingested_at < ?
                ORDER BY ingested_at ASC
                LIMIT ?
            )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final ObjectMapper objectMapper;
    private final IngestionProperties properties;

    public JdbcLogEventRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate,
            ObjectMapper objectMapper,
            IngestionProperties properties
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Override
    public SinglePersistResult insertSingle(LogEvent event) {
        try {
            List<UUID> inserted = jdbcTemplate.query(
                    SINGLE_INSERT_SQL,
                    (rs, rowNum) -> rs.getObject("id", UUID.class),
                    toParams(event)
            );
            if (!inserted.isEmpty()) {
                return new SinglePersistResult(true, inserted.getFirst(), event.ingestedAt());
            }

            List<ExistingRow> existing = jdbcTemplate.query(
                    EXISTING_SINGLE_SQL,
                    (rs, rowNum) -> new ExistingRow(
                            rs.getObject("id", UUID.class),
                            rs.getString("content_fingerprint"),
                            rs.getObject("ingested_at", OffsetDateTime.class).toInstant()
                    ),
                    event.serviceId(),
                    event.eventId().value()
            );
            if (existing.isEmpty()) {
                throw new LogPersistenceException("Failed to resolve conflicting log event state", null);
            }
            ExistingRow row = existing.getFirst();
            if (!row.contentFingerprint().equals(event.contentFingerprint())) {
                throw new LogEventConflictException(
                        "Event ID '" + event.eventId().value() + "' already exists with different content"
                );
            }
            return new SinglePersistResult(false, row.id(), row.ingestedAt());
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Unable to persist log event", ex);
        }
    }

    @Override
    public BatchPersistResult insertBatch(List<BatchCandidate> candidates) {
        int chunkSize = Math.max(1, properties.getPersistence().getBatchSize());
        int totalInserted = 0;
        int totalDuplicates = 0;
        List<BatchConflict> conflicts = new ArrayList<>();
        List<LogEvent> insertedEvents = new ArrayList<>();

        try {
            for (int start = 0; start < candidates.size(); start += chunkSize) {
                List<BatchCandidate> chunk = candidates.subList(start, Math.min(start + chunkSize, candidates.size()));
                ChunkOutcome chunkOutcome = persistChunk(chunk);
                totalInserted += chunkOutcome.inserted();
                totalDuplicates += chunkOutcome.duplicates();
                conflicts.addAll(chunkOutcome.conflicts());
                insertedEvents.addAll(chunkOutcome.insertedEvents());
            }
            return new BatchPersistResult(totalInserted, totalDuplicates, conflicts, insertedEvents);
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Unable to persist log batch", ex);
        }
    }

    @Override
    public int deleteOlderThanBatch(Instant cutoff, int batchSize) {
        try {
            return jdbcTemplate.update(
                    RETENTION_DELETE_SQL,
                    OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC),
                    batchSize
            );
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Retention cleanup failed", ex);
        }
    }

    private ChunkOutcome persistChunk(List<BatchCandidate> chunk) {
        StringBuilder sql = new StringBuilder("""
                INSERT INTO log_events (
                    id, event_id, project_id, service_id, environment, level, message,
                    logger_name, thread_name, trace_id, span_id, correlation_id,
                    exception_type, stack_trace, attributes, service_version,
                    content_fingerprint, occurred_at, ingested_at
                ) VALUES 
                """);

        List<Object> params = new ArrayList<>(chunk.size() * 19);
        for (int i = 0; i < chunk.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append("(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)");
            for (Object param : toParams(chunk.get(i).event())) {
                params.add(param);
            }
        }
        sql.append(" ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id");

        Set<String> insertedEventIds = new HashSet<>(
                jdbcTemplate.query(sql.toString(), (rs, rowNum) -> rs.getString("event_id"), params.toArray())
        );

        List<LogEvent> insertedEvents = chunk.stream()
                .map(BatchCandidate::event)
                .filter(e -> insertedEventIds.contains(e.eventId().value()))
                .toList();

        int insertedCount = insertedEventIds.size();
        if (insertedCount == chunk.size()) {
            return new ChunkOutcome(insertedCount, 0, List.of(), insertedEvents);
        }

        List<BatchCandidate> skipped = chunk.stream()
                .filter(c -> !insertedEventIds.contains(c.event().eventId().value()))
                .toList();

        UUID serviceId = chunk.getFirst().event().serviceId();
        List<String> skippedEventIds = skipped.stream()
                .map(c -> c.event().eventId().value())
                .toList();

        Map<String, String> existingFingerprints = new HashMap<>();
        namedJdbcTemplate.query(
                EXISTING_BATCH_SQL,
                new MapSqlParameterSource()
                        .addValue("serviceId", serviceId)
                        .addValue("eventIds", skippedEventIds),
                rs -> {
                    existingFingerprints.put(rs.getString("event_id"), rs.getString("content_fingerprint"));
                }
        );

        int duplicates = 0;
        List<BatchConflict> conflicts = new ArrayList<>();
        for (BatchCandidate candidate : skipped) {
            String eventId = candidate.event().eventId().value();
            String existingFp = existingFingerprints.get(eventId);
            if (existingFp != null && existingFp.equals(candidate.event().contentFingerprint())) {
                duplicates++;
            } else {
                conflicts.add(new BatchConflict(candidate.originalIndex(), eventId));
            }
        }
        return new ChunkOutcome(insertedCount, duplicates, conflicts, insertedEvents);
    }

    private Object[] toParams(LogEvent event) {
        return new Object[] {
                event.id(),
                event.eventId().value(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.level().name(),
                event.message(),
                event.loggerName(),
                event.threadName(),
                event.traceId() != null ? event.traceId().value() : null,
                event.spanId() != null ? event.spanId().value() : null,
                event.correlationId() != null ? event.correlationId().value() : null,
                event.exceptionType(),
                event.stackTrace(),
                serializeAttributes(event.attributes().values()),
                event.serviceVersion(),
                event.contentFingerprint(),
                OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(event.ingestedAt(), ZoneOffset.UTC)
        };
    }

    private String serializeAttributes(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return "{}";
        }
        return objectMapper.writeValueAsString(attributes);
    }

    private record ExistingRow(UUID id, String contentFingerprint, Instant ingestedAt) {
    }

    private record ChunkOutcome(
            int inserted,
            int duplicates,
            List<BatchConflict> conflicts,
            List<LogEvent> insertedEvents
    ) {
    }
}
