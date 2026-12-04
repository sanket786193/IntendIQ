package com.incidentiq.detection.infrastructure.persistence.adapter;

import com.incidentiq.detection.application.port.out.DetectionRuleRepositoryPort;
import com.incidentiq.detection.domain.exception.DetectionProcessingException;
import com.incidentiq.detection.domain.exception.DetectionStateConflictException;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class JdbcDetectionRuleRepositoryAdapter implements DetectionRuleRepositoryPort {

    private static final String COLUMNS = """
            id, project_id, service_id, name, description, rule_type, status, environment,
            conditions::text AS conditions_json, grouping_strategy,
            threshold_config::text AS threshold_json, window_seconds, minimum_samples,
            severity, cooldown_seconds, recovery_config::text AS recovery_json,
            suppressed_until, revision, created_by, created_at, updated_at, version
            """;

    private static final String INSERT_SQL = """
            INSERT INTO detection_rules (
                id, project_id, service_id, name, description, rule_type, status, environment,
                conditions, grouping_strategy, threshold_config, window_seconds, minimum_samples,
                severity, cooldown_seconds, recovery_config, suppressed_until, revision,
                created_by, created_at, updated_at, version
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?::jsonb, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_SQL = """
            UPDATE detection_rules
            SET service_id = ?, name = ?, description = ?, status = ?, environment = ?,
                conditions = ?::jsonb, grouping_strategy = ?, threshold_config = ?::jsonb,
                window_seconds = ?, minimum_samples = ?, severity = ?, cooldown_seconds = ?,
                recovery_config = ?::jsonb, suppressed_until = ?, revision = ?,
                updated_at = ?, version = version + 1
            WHERE id = ? AND project_id = ? AND version = ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcDetectionRuleRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public DetectionRule saveNew(DetectionRule r) {
        try {
            jdbcTemplate.update(
                    INSERT_SQL,
                    r.id(), r.projectId(), r.serviceId(), r.name(), r.description(),
                    r.ruleType().name(), r.status().name(), r.environment(),
                    objectMapper.writeValueAsString(r.conditions()),
                    r.groupingStrategy().name(),
                    objectMapper.writeValueAsString(r.thresholdConfig()),
                    r.windowSeconds(), r.minimumSamples(), r.severity().name(), r.cooldownSeconds(),
                    objectMapper.writeValueAsString(r.recoveryConfig()),
                    toUtc(r.suppressedUntil()), r.revision(), r.createdBy(),
                    toUtc(r.createdAt()), toUtc(r.updatedAt()), r.version()
            );
            return findByIdAndProjectId(r.id(), r.projectId()).orElse(r);
        } catch (DataIntegrityViolationException ex) {
            throw new DetectionStateConflictException("Detection rule uniqueness or foreign-key conflict", ex);
        } catch (DataAccessException ex) {
            throw new DetectionProcessingException("Failed to create detection rule", ex);
        }
    }

    @Override
    public DetectionRule update(DetectionRule r) {
        try {
            int updated = jdbcTemplate.update(
                    UPDATE_SQL,
                    r.serviceId(), r.name(), r.description(), r.status().name(), r.environment(),
                    objectMapper.writeValueAsString(r.conditions()),
                    r.groupingStrategy().name(),
                    objectMapper.writeValueAsString(r.thresholdConfig()),
                    r.windowSeconds(), r.minimumSamples(), r.severity().name(), r.cooldownSeconds(),
                    objectMapper.writeValueAsString(r.recoveryConfig()),
                    toUtc(r.suppressedUntil()), r.revision(), toUtc(r.updatedAt()),
                    r.id(), r.projectId(), r.version()
            );
            if (updated == 0) {
                throw new DetectionStateConflictException("Detection rule was modified concurrently", null);
            }
            return findByIdAndProjectId(r.id(), r.projectId()).orElse(r);
        } catch (DataIntegrityViolationException ex) {
            throw new DetectionStateConflictException("Detection rule uniqueness conflict", ex);
        } catch (DataAccessException ex) {
            throw new DetectionProcessingException("Failed to update detection rule", ex);
        }
    }

    @Override
    public Optional<DetectionRule> findByIdAndProjectId(UUID ruleId, UUID projectId) {
        String sql = "SELECT " + COLUMNS + " FROM detection_rules WHERE id = ? AND project_id = ?";
        return jdbcTemplate.query(sql, this::mapRow, ruleId, projectId).stream().findFirst();
    }

    @Override
    public List<DetectionRule> findActiveByProjectId(UUID projectId) {
        String sql = "SELECT " + COLUMNS + " FROM detection_rules WHERE project_id = ? AND status = 'ACTIVE' ORDER BY id ASC";
        return jdbcTemplate.query(sql, this::mapRow, projectId);
    }

    @Override
    public long countNonArchivedByProjectId(UUID projectId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_rules WHERE project_id = ? AND status <> 'ARCHIVED'",
                Long.class, projectId
        );
        return count != null ? count : 0L;
    }

    @Override
    public boolean existsNonArchivedByProjectIdAndName(UUID projectId, String name) {
        List<Integer> rows = jdbcTemplate.query(
                "SELECT 1 FROM detection_rules WHERE project_id = ? AND LOWER(name) = LOWER(?) AND status <> 'ARCHIVED' LIMIT 1",
                (rs, rowNum) -> rs.getInt(1),
                projectId, name
        );
        return !rows.isEmpty();
    }

    @Override
    public List<DetectionRule> findPageByProjectId(
            UUID projectId,
            RuleType ruleType,
            RuleStatus status,
            int page,
            int size
    ) {
        StringBuilder sql = new StringBuilder("SELECT ").append(COLUMNS)
                .append(" FROM detection_rules WHERE project_id = :projectId");
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        appendFilters(sql, params, ruleType, status);
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset");
        params.addValue("limit", size).addValue("offset", (long) page * size);
        return namedJdbcTemplate.query(sql.toString(), params, this::mapRow);
    }

    @Override
    public long countByProjectId(UUID projectId, RuleType ruleType, RuleStatus status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM detection_rules WHERE project_id = :projectId");
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        appendFilters(sql, params, ruleType, status);
        Long count = namedJdbcTemplate.queryForObject(sql.toString(), params, Long.class);
        return count != null ? count : 0L;
    }

    private void appendFilters(StringBuilder sql, MapSqlParameterSource params, RuleType ruleType, RuleStatus status) {
        if (ruleType != null) {
            sql.append(" AND rule_type = :ruleType");
            params.addValue("ruleType", ruleType.name());
        }
        if (status != null) {
            sql.append(" AND status = :status");
            params.addValue("status", status.name());
        }
    }

    private DetectionRule mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DetectionRule(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("name"),
                rs.getString("description"),
                RuleType.valueOf(rs.getString("rule_type")),
                RuleStatus.valueOf(rs.getString("status")),
                rs.getString("environment"),
                objectMapper.readValue(rs.getString("conditions_json"), RuleCondition.class),
                GroupingStrategy.valueOf(rs.getString("grouping_strategy")),
                objectMapper.readValue(rs.getString("threshold_json"), ThresholdConfig.class),
                rs.getInt("window_seconds"),
                rs.getInt("minimum_samples"),
                IncidentSeverity.valueOf(rs.getString("severity")),
                rs.getInt("cooldown_seconds"),
                objectMapper.readValue(rs.getString("recovery_json"), RecoveryConfig.class),
                toInstant(rs.getObject("suppressed_until", OffsetDateTime.class)),
                rs.getInt("revision"),
                rs.getObject("created_by", UUID.class),
                toInstant(rs.getObject("created_at", OffsetDateTime.class)),
                toInstant(rs.getObject("updated_at", OffsetDateTime.class)),
                rs.getLong("version")
        );
    }

    private OffsetDateTime toUtc(Instant i) {
        return i == null ? null : OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
    }

    private Instant toInstant(OffsetDateTime odt) {
        return odt == null ? null : odt.toInstant();
    }
}
