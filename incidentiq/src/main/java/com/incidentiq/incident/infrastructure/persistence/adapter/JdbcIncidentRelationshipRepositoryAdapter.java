package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentRelationshipRepositoryPort;
import com.incidentiq.incident.domain.model.IncidentRelationship;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcIncidentRelationshipRepositoryAdapter implements IncidentRelationshipRepositoryPort {

    private final JdbcTemplate jdbcTemplate;

    public JdbcIncidentRelationshipRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean saveIfAbsent(IncidentRelationship r) {
        int rows = jdbcTemplate.update(
                """
                INSERT INTO incident_relationships (
                    source_incident_id, target_incident_id, relationship_type, reason, created_by, created_at
                ) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (source_incident_id, target_incident_id, relationship_type) DO NOTHING
                """,
                r.sourceIncidentId(), r.targetIncidentId(), r.relationshipType().name(),
                r.reason(), r.createdBy(), OffsetDateTime.ofInstant(r.createdAt(), ZoneOffset.UTC)
        );
        return rows > 0;
    }

    @Override
    public List<IncidentRelationship> findByIncidentId(UUID incidentId) {
        String sql = """
                SELECT source_incident_id, target_incident_id, relationship_type, reason, created_by, created_at
                FROM incident_relationships
                WHERE source_incident_id = ? OR target_incident_id = ?
                ORDER BY created_at DESC
                """;
        return jdbcTemplate.query(sql, this::mapRow, incidentId, incidentId);
    }

    private IncidentRelationship mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new IncidentRelationship(
                rs.getObject("source_incident_id", UUID.class),
                rs.getObject("target_incident_id", UUID.class),
                IncidentRelationshipType.valueOf(rs.getString("relationship_type")),
                rs.getString("reason"),
                rs.getObject("created_by", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class).toInstant()
        );
    }
}
