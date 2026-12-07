package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentPostmortemRepositoryPort;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class JdbcIncidentPostmortemRepositoryAdapter implements IncidentPostmortemRepositoryPort {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcIncidentPostmortemRepositoryAdapter(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<IncidentPostmortem> findByIncidentId(UUID incidentId) {
        String sql = """
                SELECT id, incident_id, response_cycle_id, summary, impact_description, root_cause,
                       contributing_factors, detection_effectiveness, mitigation_actions, resolution_actions,
                       lessons_learned, preventive_actions::text AS preventive_json, follow_up_owner,
                       follow_up_due_date, status, created_by, updated_by, created_at, updated_at, version
                FROM incident_postmortems
                WHERE incident_id = ?
                """;
        return jdbcTemplate.query(sql, this::mapRow, incidentId).stream().findFirst();
    }

    @Override
    public IncidentPostmortem saveNew(IncidentPostmortem p) {
        jdbcTemplate.update(
                """
                INSERT INTO incident_postmortems (
                    id, incident_id, response_cycle_id, summary, impact_description, root_cause,
                    contributing_factors, detection_effectiveness, mitigation_actions, resolution_actions,
                    lessons_learned, preventive_actions, follow_up_owner, follow_up_due_date,
                    status, created_by, updated_by, created_at, updated_at, version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                p.id(), p.incidentId(), p.responseCycleId(), p.summary(), p.impactDescription(),
                p.rootCause(), p.contributingFactors(), p.detectionEffectiveness(),
                p.mitigationActions(), p.resolutionActions(), p.lessonsLearned(),
                serializeActions(p.preventiveActions()), p.followUpOwner(),
                p.followUpDueDate() != null ? Date.valueOf(p.followUpDueDate()) : null,
                p.status().name(), p.createdBy(), p.updatedBy(),
                toUtc(p.createdAt()), toUtc(p.updatedAt()), p.version()
        );
        return p;
    }

    @Override
    public IncidentPostmortem update(IncidentPostmortem p, long expectedVersion) {
        List<Long> versions = jdbcTemplate.query(
                """
                UPDATE incident_postmortems
                SET response_cycle_id = ?,
                    summary = ?,
                    impact_description = ?,
                    root_cause = ?,
                    contributing_factors = ?,
                    detection_effectiveness = ?,
                    mitigation_actions = ?,
                    resolution_actions = ?,
                    lessons_learned = ?,
                    preventive_actions = ?::jsonb,
                    follow_up_owner = ?,
                    follow_up_due_date = ?,
                    status = ?,
                    updated_by = ?,
                    updated_at = ?,
                    version = version + 1
                WHERE id = ?
                  AND version = ?
                RETURNING version
                """,
                (rs, rowNum) -> rs.getLong("version"),
                p.responseCycleId(), p.summary(), p.impactDescription(), p.rootCause(),
                p.contributingFactors(), p.detectionEffectiveness(), p.mitigationActions(),
                p.resolutionActions(), p.lessonsLearned(), serializeActions(p.preventiveActions()),
                p.followUpOwner(), p.followUpDueDate() != null ? Date.valueOf(p.followUpDueDate()) : null,
                p.status().name(), p.updatedBy(), toUtc(p.updatedAt()),
                p.id(), expectedVersion
        );
        if (versions.isEmpty()) {
            throw new IncidentVersionConflictException("Postmortem was modified concurrently");
        }
        return new IncidentPostmortem(
                p.id(), p.incidentId(), p.responseCycleId(), p.summary(), p.impactDescription(),
                p.rootCause(), p.contributingFactors(), p.detectionEffectiveness(),
                p.mitigationActions(), p.resolutionActions(), p.lessonsLearned(), p.preventiveActions(),
                p.followUpOwner(), p.followUpDueDate(), p.status(), p.createdBy(), p.updatedBy(),
                p.createdAt(), p.updatedAt(), versions.getFirst()
        );
    }

    private String serializeActions(List<String> actions) {
        try {
            return objectMapper.writeValueAsString(actions != null ? actions : List.of());
        } catch (JacksonException ex) {
            return "[]";
        }
    }

    private IncidentPostmortem mapRow(ResultSet rs, int rowNum) throws SQLException {
        String actionsRaw = rs.getString("preventive_json");
        List<String> actions = List.of();
        if (actionsRaw != null && !actionsRaw.isBlank()) {
            try {
                actions = objectMapper.readValue(actionsRaw, STRING_LIST_TYPE);
            } catch (JacksonException ignored) {
                actions = List.of();
            }
        }
        Date dueDate = rs.getDate("follow_up_due_date");
        return new IncidentPostmortem(
                rs.getObject("id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                rs.getObject("response_cycle_id", UUID.class),
                rs.getString("summary"),
                rs.getString("impact_description"),
                rs.getString("root_cause"),
                rs.getString("contributing_factors"),
                rs.getString("detection_effectiveness"),
                rs.getString("mitigation_actions"),
                rs.getString("resolution_actions"),
                rs.getString("lessons_learned"),
                actions,
                rs.getObject("follow_up_owner", UUID.class),
                dueDate != null ? dueDate.toLocalDate() : null,
                PostmortemStatus.valueOf(rs.getString("status")),
                rs.getObject("created_by", UUID.class),
                rs.getObject("updated_by", UUID.class),
                toInstant(rs, "created_at"),
                toInstant(rs, "updated_at"),
                rs.getLong("version")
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
