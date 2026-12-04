package com.incidentiq.messaging.infrastructure.persistence.adapter;

import com.incidentiq.messaging.application.port.out.ProcessedLogProjectionRepositoryPort;
import com.incidentiq.messaging.domain.model.ProcessedLogProjection;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcProcessedLogProjectionRepositoryAdapter implements ProcessedLogProjectionRepositoryPort {

    private static final String INSERT_SQL = """
            INSERT INTO processed_log_projections (
                event_id, log_id, project_id, service_id, environment, level,
                source_event_id, correlation_id, trace_id, occurred_at, processed_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private static final String FIND_RECENT_SQL = """
            SELECT event_id, log_id, project_id, service_id, environment, level,
                   source_event_id, correlation_id, trace_id, occurred_at, processed_at
            FROM processed_log_projections
            WHERE project_id = ?
            ORDER BY processed_at DESC
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcProcessedLogProjectionRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void saveProjection(ProcessedLogProjection p) {
        jdbcTemplate.update(
                INSERT_SQL,
                p.eventId(),
                p.logId(),
                p.projectId(),
                p.serviceId(),
                p.environment(),
                p.level(),
                p.sourceEventId(),
                p.correlationId(),
                p.traceId(),
                OffsetDateTime.ofInstant(p.occurredAt(), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(p.processedAt(), ZoneOffset.UTC)
        );
    }

    @Override
    public List<ProcessedLogProjection> findRecentByProjectId(UUID projectId, int limit) {
        return jdbcTemplate.query(
                FIND_RECENT_SQL,
                (rs, rowNum) -> new ProcessedLogProjection(
                        rs.getObject("event_id", UUID.class),
                        rs.getObject("log_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getObject("service_id", UUID.class),
                        rs.getString("environment"),
                        rs.getString("level"),
                        rs.getString("source_event_id"),
                        rs.getString("correlation_id"),
                        rs.getString("trace_id"),
                        rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("processed_at", OffsetDateTime.class).toInstant()
                ),
                projectId,
                limit
        );
    }
}
