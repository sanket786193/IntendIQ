package com.incidentiq.detection.infrastructure.persistence.adapter;

import com.incidentiq.detection.application.port.out.DetectionStateRepositoryPort;
import com.incidentiq.detection.domain.exception.DetectionStateConflictException;
import com.incidentiq.detection.domain.model.DetectionState;
import com.incidentiq.detection.domain.model.DetectionStateStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcDetectionStateRepositoryAdapter implements DetectionStateRepositoryPort {

    private static final String INSERT_IF_ABSENT_SQL = """
            INSERT INTO detection_states (
                id, rule_id, rule_revision, project_id, service_id, environment,
                grouping_fingerprint, active_episode_id, current_state, last_evaluation_at, version
            ) VALUES (?, ?, ?, ?, ?, ?, ?, NULL, 'IDLE', ?, 0)
            ON CONFLICT (project_id, service_id, environment, rule_id, rule_revision, grouping_fingerprint) DO NOTHING
            """;

    private static final String SELECT_FOR_UPDATE_SQL = """
            SELECT id, rule_id, rule_revision, project_id, service_id, environment, grouping_fingerprint,
                   active_episode_id, current_state, last_evaluation_at, last_observation_at,
                   last_emitted_at, recovery_candidate_since, version
            FROM detection_states
            WHERE project_id = ?
              AND service_id = ?
              AND environment = ?
              AND rule_id = ?
              AND rule_revision = ?
              AND grouping_fingerprint = ?
            FOR UPDATE
            """;

    private static final String UPDATE_SQL = """
            UPDATE detection_states
            SET active_episode_id = ?,
                current_state = ?,
                last_evaluation_at = ?,
                last_observation_at = ?,
                last_emitted_at = ?,
                recovery_candidate_since = ?,
                version = version + 1
            WHERE id = ? AND version = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcDetectionStateRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public DetectionState lockOrCreate(
            UUID ruleId,
            int ruleRevision,
            UUID projectId,
            UUID serviceId,
            String environment,
            String groupingFingerprint,
            Instant now
    ) {
        jdbcTemplate.update(
                INSERT_IF_ABSENT_SQL,
                UUID.randomUUID(), ruleId, ruleRevision, projectId, serviceId, environment,
                groupingFingerprint, toUtc(now)
        );
        return jdbcTemplate.queryForObject(
                SELECT_FOR_UPDATE_SQL,
                this::mapRow,
                projectId, serviceId, environment, ruleId, ruleRevision, groupingFingerprint
        );
    }

    @Override
    public void update(DetectionState state) {
        int updated = jdbcTemplate.update(
                UPDATE_SQL,
                state.activeEpisodeId(),
                state.currentState().name(),
                toUtc(state.lastEvaluationAt()),
                toUtc(state.lastObservationAt()),
                toUtc(state.lastEmittedAt()),
                toUtc(state.recoveryCandidateSince()),
                state.id(),
                state.version()
        );
        if (updated == 0) {
            throw new DetectionStateConflictException("Concurrent modification on detection state " + state.id(), null);
        }
    }

    @Override
    public long countActiveGroupsForRule(UUID ruleId, int ruleRevision) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_states WHERE rule_id = ? AND rule_revision = ?",
                Long.class, ruleId, ruleRevision
        );
        return count != null ? count : 0L;
    }

    @Override
    public boolean existsGroup(
            UUID projectId,
            UUID serviceId,
            String environment,
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint
    ) {
        List<Integer> rows = jdbcTemplate.query(
                """
                SELECT 1 FROM detection_states
                WHERE project_id = ? AND service_id = ? AND environment = ?
                  AND rule_id = ? AND rule_revision = ? AND grouping_fingerprint = ?
                LIMIT 1
                """,
                (rs, rowNum) -> rs.getInt(1),
                projectId, serviceId, environment, ruleId, ruleRevision, groupingFingerprint
        );
        return !rows.isEmpty();
    }

    @Override
    public List<DetectionState> findActiveStates(int limit) {
        return jdbcTemplate.query(
                """
                SELECT id, rule_id, rule_revision, project_id, service_id, environment, grouping_fingerprint,
                       active_episode_id, current_state, last_evaluation_at, last_observation_at,
                       last_emitted_at, recovery_candidate_since, version
                FROM detection_states
                WHERE current_state = 'ACTIVE'
                ORDER BY last_evaluation_at ASC
                LIMIT ?
                """,
                this::mapRow,
                limit
        );
    }

    @Override
    public long countAllActiveStates() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_states WHERE current_state = 'ACTIVE'",
                Long.class
        );
        return count != null ? count : 0L;
    }

    private DetectionState mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DetectionState(
                rs.getObject("id", UUID.class),
                rs.getObject("rule_id", UUID.class),
                rs.getInt("rule_revision"),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("environment"),
                rs.getString("grouping_fingerprint"),
                rs.getObject("active_episode_id", UUID.class),
                DetectionStateStatus.valueOf(rs.getString("current_state")),
                toInstant(rs.getObject("last_evaluation_at", OffsetDateTime.class)),
                toInstant(rs.getObject("last_observation_at", OffsetDateTime.class)),
                toInstant(rs.getObject("last_emitted_at", OffsetDateTime.class)),
                toInstant(rs.getObject("recovery_candidate_since", OffsetDateTime.class)),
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
