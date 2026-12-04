package com.incidentiq.detection.infrastructure.persistence.adapter;

import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.domain.exception.DetectionStateConflictException;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcDetectionCandidateRepositoryAdapter implements DetectionCandidateRepositoryPort {

    private static final String COLUMNS = """
            id, episode_id, project_id, service_id, environment, rule_id, rule_revision,
            rule_type, fingerprint, fingerprint_version, severity, reason, observed_value,
            threshold_snapshot::text AS threshold_json, window_start, window_end,
            occurrence_count, first_detected_at, last_observed_at, recovered_at,
            recovery_reason, state, version
            """;

    private static final String INSERT_SQL = """
            INSERT INTO detection_candidates (
                id, episode_id, project_id, service_id, environment, rule_id, rule_revision,
                rule_type, fingerprint, fingerprint_version, severity, reason, observed_value,
                threshold_snapshot, window_start, window_end, occurrence_count,
                first_detected_at, last_observed_at, state, version
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    public JdbcDetectionCandidateRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
    }

    @Override
    public Optional<DetectionCandidate> findActiveByEpisodeId(UUID episodeId) {
        String sql = "SELECT " + COLUMNS + " FROM detection_candidates WHERE episode_id = ? AND state = 'ACTIVE'";
        return jdbcTemplate.query(sql, this::mapRow, episodeId).stream().findFirst();
    }

    @Override
    public Optional<DetectionCandidate> findByIdAndProjectId(UUID candidateId, UUID projectId) {
        String sql = "SELECT " + COLUMNS + " FROM detection_candidates WHERE id = ? AND project_id = ?";
        return jdbcTemplate.query(sql, this::mapRow, candidateId, projectId).stream().findFirst();
    }

    @Override
    public DetectionCandidate insertActive(DetectionCandidate c) {
        try {
            jdbcTemplate.update(
                    INSERT_SQL,
                    c.id(), c.episodeId(), c.projectId(), c.serviceId(), c.environment(),
                    c.ruleId(), c.ruleRevision(), c.ruleType().name(), c.fingerprint(),
                    c.fingerprintVersion(), c.severity().name(), c.reason(), c.observedValue(),
                    c.thresholdSnapshotJson(), toUtc(c.windowStart()), toUtc(c.windowEnd()),
                    c.occurrenceCount(), toUtc(c.firstDetectedAt()), toUtc(c.lastObservedAt()),
                    c.state().name(), c.version()
            );
            return c;
        } catch (DataIntegrityViolationException ex) {
            throw new DetectionStateConflictException("Active detection episode already exists for grouping key", ex);
        }
    }

    @Override
    public void updateActiveObservation(
            UUID candidateId,
            IncidentSeverity severity,
            String reason,
            double observedValue,
            Instant windowStart,
            Instant windowEnd,
            Instant lastObservedAt
    ) {
        jdbcTemplate.update(
                """
                UPDATE detection_candidates
                SET severity = ?,
                    reason = ?,
                    observed_value = ?,
                    window_start = ?,
                    window_end = ?,
                    occurrence_count = occurrence_count + 1,
                    last_observed_at = GREATEST(last_observed_at, ?),
                    version = version + 1
                WHERE id = ? AND state = 'ACTIVE'
                """,
                severity.name(), reason, observedValue,
                toUtc(windowStart), toUtc(windowEnd), toUtc(lastObservedAt), candidateId
        );
    }

    @Override
    public void markRecovered(UUID candidateId, Instant recoveredAt, String recoveryReason) {
        jdbcTemplate.update(
                """
                UPDATE detection_candidates
                SET state = 'RECOVERED',
                    recovered_at = ?,
                    recovery_reason = ?,
                    version = version + 1
                WHERE id = ? AND state = 'ACTIVE'
                """,
                toUtc(recoveredAt), recoveryReason, candidateId
        );
    }

    @Override
    public List<DetectionCandidate> findPageByProject(
            UUID projectId,
            UUID serviceId,
            String environment,
            IncidentSeverity severity,
            UUID ruleId,
            EpisodeState state,
            String fingerprint,
            Instant startTime,
            Instant endTime,
            int page,
            int size
    ) {
        StringBuilder sql = new StringBuilder("SELECT ").append(COLUMNS)
                .append(" FROM detection_candidates WHERE project_id = :projectId");
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        appendFilters(sql, params, serviceId, environment, severity, ruleId, state, fingerprint, startTime, endTime);
        sql.append(" ORDER BY first_detected_at DESC, id DESC LIMIT :limit OFFSET :offset");
        params.addValue("limit", size).addValue("offset", (long) page * size);
        return namedJdbcTemplate.query(sql.toString(), params, this::mapRow);
    }

    @Override
    public long countByProject(
            UUID projectId,
            UUID serviceId,
            String environment,
            IncidentSeverity severity,
            UUID ruleId,
            EpisodeState state,
            String fingerprint,
            Instant startTime,
            Instant endTime
    ) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM detection_candidates WHERE project_id = :projectId");
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        appendFilters(sql, params, serviceId, environment, severity, ruleId, state, fingerprint, startTime, endTime);
        Long count = namedJdbcTemplate.queryForObject(sql.toString(), params, Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public long countAllActiveEpisodes() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_candidates WHERE state = 'ACTIVE'",
                Long.class
        );
        return count != null ? count : 0L;
    }

    private void appendFilters(
            StringBuilder sql,
            MapSqlParameterSource params,
            UUID serviceId,
            String environment,
            IncidentSeverity severity,
            UUID ruleId,
            EpisodeState state,
            String fingerprint,
            Instant startTime,
            Instant endTime
    ) {
        if (serviceId != null) {
            sql.append(" AND service_id = :serviceId");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append(" AND environment = :environment");
            params.addValue("environment", environment.trim().toUpperCase());
        }
        if (severity != null) {
            sql.append(" AND severity = :severity");
            params.addValue("severity", severity.name());
        }
        if (ruleId != null) {
            sql.append(" AND rule_id = :ruleId");
            params.addValue("ruleId", ruleId);
        }
        if (state != null) {
            sql.append(" AND state = :state");
            params.addValue("state", state.name());
        }
        if (fingerprint != null && !fingerprint.isBlank()) {
            sql.append(" AND fingerprint = :fingerprint");
            params.addValue("fingerprint", fingerprint.trim());
        }
        if (startTime != null) {
            sql.append(" AND first_detected_at >= :startTime");
            params.addValue("startTime", toUtc(startTime));
        }
        if (endTime != null) {
            sql.append(" AND first_detected_at <= :endTime");
            params.addValue("endTime", toUtc(endTime));
        }
    }

    private DetectionCandidate mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DetectionCandidate(
                rs.getObject("id", UUID.class),
                rs.getObject("episode_id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("environment"),
                rs.getObject("rule_id", UUID.class),
                rs.getInt("rule_revision"),
                RuleType.valueOf(rs.getString("rule_type")),
                rs.getString("fingerprint"),
                rs.getInt("fingerprint_version"),
                IncidentSeverity.valueOf(rs.getString("severity")),
                rs.getString("reason"),
                rs.getDouble("observed_value"),
                rs.getString("threshold_json"),
                toInstant(rs.getObject("window_start", OffsetDateTime.class)),
                toInstant(rs.getObject("window_end", OffsetDateTime.class)),
                rs.getLong("occurrence_count"),
                toInstant(rs.getObject("first_detected_at", OffsetDateTime.class)),
                toInstant(rs.getObject("last_observed_at", OffsetDateTime.class)),
                toInstant(rs.getObject("recovered_at", OffsetDateTime.class)),
                rs.getString("recovery_reason"),
                EpisodeState.valueOf(rs.getString("state")),
                rs.getLong("version"),
                List.of()
        );
    }

    private OffsetDateTime toUtc(Instant i) {
        return i == null ? null : OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
    }

    private Instant toInstant(OffsetDateTime odt) {
        return odt == null ? null : odt.toInstant();
    }
}
