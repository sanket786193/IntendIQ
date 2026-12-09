package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcIncidentEvidenceRepositoryAdapter implements IncidentEvidenceRepositoryPort {

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    public JdbcIncidentEvidenceRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
    }

    @Override
    public boolean saveIfAbsent(IncidentEvidence e) {
        int rows = jdbcTemplate.update(
                """
                INSERT INTO incident_evidence (
                    id, incident_id, evidence_type, source_resource_id, sanitized_summary,
                    source_timestamp, associated_by, associated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (incident_id, evidence_type, source_resource_id) DO NOTHING
                """,
                e.id(), e.incidentId(), e.evidenceType().name(), e.sourceResourceId(),
                e.sanitizedSummary(), toUtc(e.sourceTimestamp()), e.associatedBy(), toUtc(e.associatedAt())
        );
        return rows > 0;
    }

    @Override
    public int countByIncidentId(UUID incidentId) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incident_evidence WHERE incident_id = ?",
                Integer.class,
                incidentId
        );
        return cnt != null ? cnt : 0;
    }

    @Override
    public Map<UUID, Integer> countByIncidentIds(Collection<UUID> incidentIds) {
        if (incidentIds == null || incidentIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> counts = new HashMap<>();
        namedJdbcTemplate.query(
                "SELECT incident_id, COUNT(*) AS cnt FROM incident_evidence WHERE incident_id IN (:ids) GROUP BY incident_id",
                new MapSqlParameterSource("ids", incidentIds),
                rs -> {
                    counts.put(rs.getObject("incident_id", UUID.class), rs.getInt("cnt"));
                }
        );
        return counts;
    }

    @Override
    public List<IncidentEvidence> findByIncidentId(UUID incidentId, int page, int size) {
        String sql = """
                SELECT id, incident_id, evidence_type, source_resource_id, sanitized_summary,
                       source_timestamp, associated_by, associated_at
                FROM incident_evidence
                WHERE incident_id = ?
                ORDER BY associated_at DESC, id DESC
                LIMIT ? OFFSET ?
                """;
        return jdbcTemplate.query(sql, this::mapRow, incidentId, size, (long) page * size);
    }

    @Override
    public int transferEvidenceToTarget(UUID sourceIncidentId, UUID targetIncidentId) {
        return jdbcTemplate.update(
                """
                INSERT INTO incident_evidence (
                    id, incident_id, evidence_type, source_resource_id, sanitized_summary,
                    source_timestamp, associated_by, associated_at
                )
                SELECT id, ?, evidence_type, source_resource_id, sanitized_summary,
                       source_timestamp, associated_by, associated_at
                FROM incident_evidence
                WHERE incident_id = ?
                ON CONFLICT (incident_id, evidence_type, source_resource_id) DO NOTHING
                """,
                targetIncidentId, sourceIncidentId
        );
    }

    private IncidentEvidence mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new IncidentEvidence(
                rs.getObject("id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                IncidentEvidenceType.valueOf(rs.getString("evidence_type")),
                rs.getString("source_resource_id"),
                rs.getString("sanitized_summary"),
                toInstant(rs, "source_timestamp"),
                rs.getObject("associated_by", UUID.class),
                toInstant(rs, "associated_at")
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
