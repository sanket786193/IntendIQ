package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentTimelineRepositoryPort;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class JdbcIncidentTimelineRepositoryAdapter implements IncidentTimelineRepositoryPort {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcIncidentTimelineRepositoryAdapter(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void append(IncidentTimelineEntry e) {
        String metadataJson;
        try {
            metadataJson = objectMapper.writeValueAsString(e.metadata() != null ? e.metadata() : Map.of());
        } catch (JacksonException ex) {
            metadataJson = "{}";
        }
        String sql = e.dedupKey() == null
                ? """
                  INSERT INTO incident_timeline (
                      id, incident_id, event_type, actor_type, actor_id, previous_status,
                      new_status, summary, metadata, correlation_id, dedup_key, occurred_at, recorded_at
                  ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, NULL, ?, ?)
                  """
                : """
                  INSERT INTO incident_timeline (
                      id, incident_id, event_type, actor_type, actor_id, previous_status,
                      new_status, summary, metadata, correlation_id, dedup_key, occurred_at, recorded_at
                  ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)
                  ON CONFLICT (incident_id, dedup_key) WHERE dedup_key IS NOT NULL DO NOTHING
                  """;

        if (e.dedupKey() == null) {
            jdbcTemplate.update(
                    sql,
                    e.id(), e.incidentId(), e.eventType().name(), e.actorType().name(), e.actorId(),
                    e.previousStatus() != null ? e.previousStatus().name() : null,
                    e.newStatus() != null ? e.newStatus().name() : null,
                    e.summary(), metadataJson, e.correlationId(),
                    toUtc(e.occurredAt()), toUtc(e.recordedAt())
            );
        } else {
            jdbcTemplate.update(
                    sql,
                    e.id(), e.incidentId(), e.eventType().name(), e.actorType().name(), e.actorId(),
                    e.previousStatus() != null ? e.previousStatus().name() : null,
                    e.newStatus() != null ? e.newStatus().name() : null,
                    e.summary(), metadataJson, e.correlationId(), e.dedupKey(),
                    toUtc(e.occurredAt()), toUtc(e.recordedAt())
            );
        }
    }

    @Override
    public List<IncidentTimelineEntry> findByIncidentId(
            UUID incidentId, Instant afterOccurredAt, UUID afterId, int limit
    ) {
        String sql = """
                SELECT id, incident_id, event_type, actor_type, actor_id, previous_status,
                       new_status, summary, metadata::text AS metadata_json, correlation_id,
                       dedup_key, occurred_at, recorded_at
                FROM incident_timeline
                WHERE incident_id = ?
                  AND (occurred_at > ? OR (occurred_at = ? AND id > ?))
                ORDER BY occurred_at ASC, id ASC
                LIMIT ?
                """;
        OffsetDateTime afterUtc = toUtc(afterOccurredAt);
        return jdbcTemplate.query(sql, this::mapRow, incidentId, afterUtc, afterUtc, afterId, limit);
    }

    @Override
    public long countByIncidentId(UUID incidentId) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incident_timeline WHERE incident_id = ?",
                Long.class,
                incidentId
        );
        return cnt != null ? cnt : 0L;
    }

    @Override
    public List<IncidentTimelineEntry> findByIncidentIdPaged(UUID incidentId, int page, int size) {
        String sql = """
                SELECT id, incident_id, event_type, actor_type, actor_id, previous_status,
                       new_status, summary, metadata::text AS metadata_json, correlation_id,
                       dedup_key, occurred_at, recorded_at
                FROM incident_timeline
                WHERE incident_id = ?
                ORDER BY occurred_at ASC, id ASC
                LIMIT ? OFFSET ?
                """;
        return jdbcTemplate.query(sql, this::mapRow, incidentId, size, (long) page * size);
    }

    private IncidentTimelineEntry mapRow(ResultSet rs, int rowNum) throws SQLException {
        String prev = rs.getString("previous_status");
        String next = rs.getString("new_status");
        String metaRaw = rs.getString("metadata_json");
        Map<String, Object> metadata = Map.of();
        if (metaRaw != null && !metaRaw.isBlank()) {
            try {
                metadata = objectMapper.readValue(metaRaw, MAP_TYPE);
            } catch (JacksonException ignored) {
                metadata = Map.of();
            }
        }
        return new IncidentTimelineEntry(
                rs.getObject("id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                IncidentTimelineEventType.valueOf(rs.getString("event_type")),
                ActorType.valueOf(rs.getString("actor_type")),
                rs.getObject("actor_id", UUID.class),
                prev != null ? IncidentStatus.valueOf(prev) : null,
                next != null ? IncidentStatus.valueOf(next) : null,
                rs.getString("summary"),
                metadata,
                rs.getString("correlation_id"),
                rs.getString("dedup_key"),
                toInstant(rs, "occurred_at"),
                toInstant(rs, "recorded_at")
        );
    }

    private OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime odt = rs.getObject(col, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
