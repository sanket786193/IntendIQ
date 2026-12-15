package com.incidentiq.ingestion.infrastructure.persistence.adapter;

import com.incidentiq.ingestion.application.pipeline.LogCursorCodec;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.out.LogSearchPort;
import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.domain.exception.LogPersistenceException;
import com.incidentiq.ingestion.domain.model.LogLevel;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Parameterized keyset-paginated PostgreSQL query adapter for log retrieval and filtering.
 */
@Component
public class JdbcLogSearchAdapter implements LogSearchPort, LogHistoryQueryPort {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcLogSearchAdapter(NamedParameterJdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public CursorPageResult<LogSummaryResult> search(SearchLogsQuery query, DecodedCursor cursor) {
        StringBuilder sql = new StringBuilder("""
                SELECT l.id, l.event_id, l.service_id, s.name AS service_name, l.environment, l.level, l.message,
                       l.trace_id, l.correlation_id, l.exception_type, l.occurred_at, l.ingested_at
                FROM log_events l
                LEFT JOIN monitored_services s ON s.id = l.service_id
                WHERE l.project_id = :projectId
                """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", query.projectId());

        if (query.serviceId() != null) {
            sql.append(" AND l.service_id = :serviceId");
            params.addValue("serviceId", query.serviceId());
        }
        if (query.level() != null) {
            sql.append(" AND l.level = :level");
            params.addValue("level", query.level().name());
        }
        if (query.environment() != null && !query.environment().isBlank()) {
            sql.append(" AND l.environment = :environment");
            params.addValue("environment", query.environment().trim().toUpperCase(Locale.ROOT));
        }
        if (query.startTime() != null) {
            sql.append(" AND l.occurred_at >= :startTime");
            params.addValue("startTime", OffsetDateTime.ofInstant(query.startTime(), ZoneOffset.UTC));
        }
        if (query.endTime() != null) {
            sql.append(" AND l.occurred_at <= :endTime");
            params.addValue("endTime", OffsetDateTime.ofInstant(query.endTime(), ZoneOffset.UTC));
        }
        if (query.traceId() != null) {
            sql.append(" AND l.trace_id = :traceId");
            params.addValue("traceId", query.traceId());
        }
        if (query.correlationId() != null) {
            sql.append(" AND l.correlation_id = :correlationId");
            params.addValue("correlationId", query.correlationId());
        }
        if (query.messageKeyword() != null) {
            String escaped = query.messageKeyword()
                    .toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            sql.append(" AND LOWER(l.message) LIKE :keyword ESCAPE '\\'");
            params.addValue("keyword", "%" + escaped + "%");
        }
        if (cursor != null) {
            sql.append(" AND (l.occurred_at < :cursorOccurredAt OR (l.occurred_at = :cursorOccurredAt AND l.id < :cursorId))");
            params.addValue("cursorOccurredAt", OffsetDateTime.ofInstant(cursor.occurredAt(), ZoneOffset.UTC));
            params.addValue("cursorId", cursor.id());
        }

        sql.append(" ORDER BY l.occurred_at DESC, l.id DESC LIMIT :limitPlusOne");
        params.addValue("limitPlusOne", query.limit() + 1);

        try {
            List<LogSummaryResult> fetched = jdbcTemplate.query(
                    sql.toString(),
                    params,
                    (rs, rowNum) -> mapSummary(rs)
            );

            boolean hasMore = fetched.size() > query.limit();
            List<LogSummaryResult> items = hasMore ? fetched.subList(0, query.limit()) : fetched;
            String nextCursor = null;
            if (hasMore && !items.isEmpty()) {
                LogSummaryResult last = items.getLast();
                nextCursor = LogCursorCodec.encode(last.occurredAt(), last.id());
            }
            return new CursorPageResult<>(items, nextCursor, hasMore);
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Failed to query log events", ex);
        }
    }

    @Override
    public Optional<LogDetailResult> findByIdAndProjectId(UUID logId, UUID projectId) {
        String sql = """
                SELECT l.id, l.event_id, l.project_id, l.service_id, s.name AS service_name, l.environment, l.level, l.message,
                       l.logger_name, l.thread_name, l.trace_id, l.span_id, l.correlation_id,
                       l.exception_type, l.stack_trace, l.attributes::text AS attributes_json,
                       l.service_version, l.occurred_at, l.ingested_at
                FROM log_events l
                LEFT JOIN monitored_services s ON s.id = l.service_id
                WHERE l.id = :logId AND l.project_id = :projectId
                """;
        try {
            List<LogDetailResult> rows = jdbcTemplate.query(
                    sql,
                    new MapSqlParameterSource()
                            .addValue("logId", logId)
                            .addValue("projectId", projectId),
                    (rs, rowNum) -> mapDetail(rs)
            );
            return rows.stream().findFirst();
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Failed to load log event detail", ex);
        }
    }

    private LogSummaryResult mapSummary(ResultSet rs) throws SQLException {
        return new LogSummaryResult(
                rs.getObject("id", UUID.class),
                rs.getString("event_id"),
                rs.getObject("service_id", UUID.class),
                rs.getString("service_name"),
                rs.getString("environment"),
                LogLevel.valueOf(rs.getString("level")),
                rs.getString("message"),
                rs.getString("trace_id"),
                rs.getString("correlation_id"),
                rs.getString("exception_type"),
                toInstant(rs, "occurred_at"),
                toInstant(rs, "ingested_at")
        );
    }

    private LogDetailResult mapDetail(ResultSet rs) throws SQLException {
        String attrJson = rs.getString("attributes_json");
        Map<String, Object> attrs = (attrJson == null || attrJson.isBlank())
                ? Map.of()
                : objectMapper.readValue(attrJson, MAP_TYPE);

        return new LogDetailResult(
                rs.getObject("id", UUID.class),
                rs.getString("event_id"),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("service_name"),
                rs.getString("environment"),
                LogLevel.valueOf(rs.getString("level")),
                rs.getString("message"),
                rs.getString("logger_name"),
                rs.getString("thread_name"),
                rs.getString("trace_id"),
                rs.getString("span_id"),
                rs.getString("correlation_id"),
                rs.getString("exception_type"),
                rs.getString("stack_trace"),
                attrs,
                rs.getString("service_version"),
                toInstant(rs, "occurred_at"),
                toInstant(rs, "ingested_at")
        );
    }

    @Override
    public List<HistoricalLogSample> findBoundedLogsForSimulation(
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant startTime,
            Instant endTime,
            int maxEvents
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, event_id, project_id, service_id, environment, level, message,
                       exception_type, logger_name, stack_trace,
                       attributes::text AS attributes_json, trace_id, correlation_id, occurred_at
                FROM log_events
                WHERE project_id = :projectId
                  AND occurred_at >= :startTime
                  AND occurred_at <= :endTime
                """);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("startTime", OffsetDateTime.ofInstant(startTime, ZoneOffset.UTC))
                .addValue("endTime", OffsetDateTime.ofInstant(endTime, ZoneOffset.UTC))
                .addValue("limit", Math.max(1, maxEvents));

        if (serviceId != null) {
            sql.append(" AND service_id = :serviceId");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append(" AND environment = :environment");
            params.addValue("environment", environment.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY occurred_at ASC, id ASC LIMIT :limit");

        try {
            return jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
                String attrJson = rs.getString("attributes_json");
                Map<String, Object> attrs = (attrJson == null || attrJson.isBlank())
                        ? Map.of()
                        : objectMapper.readValue(attrJson, MAP_TYPE);
                return new HistoricalLogSample(
                        rs.getObject("id", UUID.class),
                        rs.getString("event_id"),
                        rs.getObject("project_id", UUID.class),
                        rs.getObject("service_id", UUID.class),
                        rs.getString("environment"),
                        rs.getString("level"),
                        rs.getString("message"),
                        rs.getString("exception_type"),
                        rs.getString("logger_name"),
                        extractTopFrame(rs.getString("stack_trace")),
                        extractStringAttr(attrs, "eventCategory", 100),
                        extractStringAttr(attrs, "requestId", 128),
                        extractIntAttr(attrs, "httpStatus"),
                        extractNonNegativeLongAttr(attrs, "durationMs"),
                        rs.getString("trace_id"),
                        rs.getString("correlation_id"),
                        toInstant(rs, "occurred_at")
                );
            });
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Failed to load bounded log history for simulation", ex);
        }
    }

    @Override
    public List<SanitizedEvidenceLog> findSanitizedLogsByIds(UUID projectId, java.util.Collection<UUID> logIds) {
        if (projectId == null || logIds == null || logIds.isEmpty()) {
            return List.of();
        }
        List<UUID> boundedIds = logIds.stream().filter(java.util.Objects::nonNull).distinct().limit(50).toList();
        if (boundedIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT id, service_id, environment, level, message, exception_type,
                       trace_id, correlation_id, occurred_at
                FROM log_events
                WHERE project_id = :projectId
                  AND id IN (:logIds)
                ORDER BY occurred_at DESC, id DESC
                """;
        try {
            return jdbcTemplate.query(
                    sql,
                    new MapSqlParameterSource()
                            .addValue("projectId", projectId)
                            .addValue("logIds", boundedIds),
                    (rs, rowNum) -> new SanitizedEvidenceLog(
                            rs.getObject("id", UUID.class),
                            rs.getObject("service_id", UUID.class),
                            rs.getString("environment"),
                            rs.getString("level"),
                            rs.getString("message"),
                            rs.getString("exception_type"),
                            rs.getString("trace_id"),
                            rs.getString("correlation_id"),
                            toInstant(rs, "occurred_at")
                    )
            );
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Failed to load sanitized log evidence records", ex);
        }
    }

    @Override
    public List<HistoricalLogSample> findRecentRelevantLogsForAnalysis(
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant startTime,
            Instant endTime,
            String traceId,
            String levelFilter,
            String keyword,
            int maxEvents
    ) {
        if (projectId == null || startTime == null || endTime == null) {
            return List.of();
        }
        int boundedLimit = Math.min(Math.max(1, maxEvents), 100);
        StringBuilder sql = new StringBuilder("""
                SELECT id, event_id, project_id, service_id, environment, level, message,
                       exception_type, logger_name, stack_trace,
                       attributes::text AS attributes_json, trace_id, correlation_id, occurred_at
                FROM log_events
                WHERE project_id = :projectId
                  AND occurred_at >= :startTime
                  AND occurred_at <= :endTime
                """);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("startTime", OffsetDateTime.ofInstant(startTime, ZoneOffset.UTC))
                .addValue("endTime", OffsetDateTime.ofInstant(endTime, ZoneOffset.UTC))
                .addValue("limit", boundedLimit);

        if (serviceId != null) {
            sql.append(" AND service_id = :serviceId");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append(" AND environment = :environment");
            params.addValue("environment", environment.trim().toUpperCase(Locale.ROOT));
        }
        if (traceId != null && !traceId.isBlank()) {
            sql.append(" AND trace_id = :traceId");
            params.addValue("traceId", traceId.trim());
        }
        if (levelFilter != null && !levelFilter.isBlank()) {
            sql.append(" AND level = :levelFilter");
            params.addValue("levelFilter", levelFilter.trim().toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            sql.append(" AND LOWER(message) LIKE :keyword ESCAPE '\\'");
            params.addValue("keyword", "%" + escaped + "%");
        }
        sql.append(" ORDER BY occurred_at DESC, id DESC LIMIT :limit");

        try {
            return jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
                String attrJson = rs.getString("attributes_json");
                Map<String, Object> attrs = (attrJson == null || attrJson.isBlank())
                        ? Map.of()
                        : objectMapper.readValue(attrJson, MAP_TYPE);
                return new HistoricalLogSample(
                        rs.getObject("id", UUID.class),
                        rs.getString("event_id"),
                        rs.getObject("project_id", UUID.class),
                        rs.getObject("service_id", UUID.class),
                        rs.getString("environment"),
                        rs.getString("level"),
                        rs.getString("message"),
                        rs.getString("exception_type"),
                        rs.getString("logger_name"),
                        extractTopFrame(rs.getString("stack_trace")),
                        extractStringAttr(attrs, "eventCategory", 100),
                        extractStringAttr(attrs, "requestId", 128),
                        extractIntAttr(attrs, "httpStatus"),
                        extractNonNegativeLongAttr(attrs, "durationMs"),
                        rs.getString("trace_id"),
                        rs.getString("correlation_id"),
                        toInstant(rs, "occurred_at")
                );
            });
        } catch (DataAccessException ex) {
            throw new LogPersistenceException("Failed to query relevant logs for analysis", ex);
        }
    }

    private String extractTopFrame(String stackTrace) {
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
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }

    private Integer extractIntAttr(Map<String, Object> attrs, String key) {
        Object val = attrs.get(key);
        if (val instanceof Number n) {
            int i = n.intValue();
            return (i >= 100 && i <= 599) ? i : null;
        }
        return null;
    }

    private Long extractNonNegativeLongAttr(Map<String, Object> attrs, String key) {
        Object val = attrs.get(key);
        if (val instanceof Number n) {
            long l = n.longValue();
            return l >= 0 ? l : null;
        }
        return null;
    }

    private Instant toInstant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime odt = rs.getObject(column, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
