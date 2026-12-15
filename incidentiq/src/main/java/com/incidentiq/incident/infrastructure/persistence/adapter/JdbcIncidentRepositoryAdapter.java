package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult.ResponseTimeDistribution;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentDetectionLink;
import com.incidentiq.incident.domain.model.IncidentId;
import com.incidentiq.incident.domain.model.IncidentResolution;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.ResolutionCategory;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcIncidentRepositoryAdapter implements IncidentRepositoryPort {

    private static final Map<String, String> ALLOWED_SORT_COLUMNS = Map.of(
            "createdAt", "i.created_at",
            "updatedAt", "i.updated_at",
            "lastActivityAt", "i.last_activity_at",
            "severity", "i.severity",
            "status", "i.status"
    );

    private static final String COLUMNS = """
            id, project_id, service_id, incident_reference, title, description,
            source, status, severity, original_severity, environment, assigned_to,
            primary_detection_candidate_id, primary_detection_episode_id, fingerprint,
            detection_rule_id, detection_rule_type, detection_observed_value,
            detection_threshold, detection_window_seconds, detection_recovered_at,
            detection_recovery_reason, investigation_summary, suspected_cause,
            mitigation_summary, merged_into_incident_id, manual_idempotency_key,
            first_observed_at, created_at, acknowledged_at, acknowledged_by,
            investigation_started_at, mitigated_at, resolved_at, last_activity_at,
            reopen_count, created_by, updated_at, version
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    public JdbcIncidentRepositoryAdapter(JdbcTemplate jdbcTemplate, NamedParameterJdbcTemplate namedJdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
    }

    @Override
    public String nextIncidentReference(UUID projectId) {
        Long seq = jdbcTemplate.queryForObject(
                """
                INSERT INTO incident_reference_counters (project_id, next_number)
                VALUES (?, 2)
                ON CONFLICT (project_id) DO UPDATE
                SET next_number = incident_reference_counters.next_number + 1
                RETURNING next_number - 1
                """,
                Long.class,
                projectId
        );
        long num = seq != null ? seq : 1L;
        return String.format(Locale.ROOT, "INC-%06d", num);
    }

    @Override
    public Incident insertNew(Incident i) {
        jdbcTemplate.update(
                """
                INSERT INTO incidents (
                    id, project_id, service_id, incident_reference, title, description,
                    source, status, severity, original_severity, environment, assigned_to,
                    primary_detection_candidate_id, primary_detection_episode_id, fingerprint,
                    detection_rule_id, detection_rule_type, detection_observed_value,
                    detection_threshold, detection_window_seconds, detection_recovered_at,
                    detection_recovery_reason, investigation_summary, suspected_cause,
                    mitigation_summary, merged_into_incident_id, manual_idempotency_key,
                    first_observed_at, created_at, acknowledged_at, acknowledged_by,
                    investigation_started_at, mitigated_at, resolved_at, last_activity_at,
                    reopen_count, created_by, updated_at, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                """,
                insertParams(i)
        );
        return i;
    }

    @Override
    public Incident insertManualIgnoringIdempotencyConflict(Incident i) {
        if (i.getManualIdempotencyKey() == null) {
            return insertNew(i);
        }
        List<Incident> inserted = jdbcTemplate.query(
                """
                INSERT INTO incidents (
                    id, project_id, service_id, incident_reference, title, description,
                    source, status, severity, original_severity, environment, assigned_to,
                    primary_detection_candidate_id, primary_detection_episode_id, fingerprint,
                    detection_rule_id, detection_rule_type, detection_observed_value,
                    detection_threshold, detection_window_seconds, detection_recovered_at,
                    detection_recovery_reason, investigation_summary, suspected_cause,
                    mitigation_summary, merged_into_incident_id, manual_idempotency_key,
                    first_observed_at, created_at, acknowledged_at, acknowledged_by,
                    investigation_started_at, mitigated_at, resolved_at, last_activity_at,
                    reopen_count, created_by, updated_at, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                ON CONFLICT (project_id, manual_idempotency_key)
                WHERE manual_idempotency_key IS NOT NULL
                DO NOTHING
                RETURNING\s""" + COLUMNS,
                this::mapIncident,
                insertParams(i)
        );
        return inserted.isEmpty() ? null : inserted.getFirst();
    }

    @Override
    public Incident insertAutomaticIgnoringEpisodeConflict(Incident i) {
        List<Incident> inserted = jdbcTemplate.query(
                """
                INSERT INTO incidents (
                    id, project_id, service_id, incident_reference, title, description,
                    source, status, severity, original_severity, environment, assigned_to,
                    primary_detection_candidate_id, primary_detection_episode_id, fingerprint,
                    detection_rule_id, detection_rule_type, detection_observed_value,
                    detection_threshold, detection_window_seconds, detection_recovered_at,
                    detection_recovery_reason, investigation_summary, suspected_cause,
                    mitigation_summary, merged_into_incident_id, manual_idempotency_key,
                    first_observed_at, created_at, acknowledged_at, acknowledged_by,
                    investigation_started_at, mitigated_at, resolved_at, last_activity_at,
                    reopen_count, created_by, updated_at, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                ON CONFLICT (primary_detection_episode_id)
                WHERE primary_detection_episode_id IS NOT NULL
                DO NOTHING
                RETURNING\s""" + COLUMNS,
                this::mapIncident,
                insertParams(i)
        );
        return inserted.isEmpty() ? null : inserted.getFirst();
    }

    @Override
    public Incident updateWithExpectedVersion(Incident i, long expectedVersion) {
        List<Long> newVersions = jdbcTemplate.query(
                """
                UPDATE incidents
                SET title = ?,
                    description = ?,
                    status = ?,
                    severity = ?,
                    assigned_to = ?,
                    detection_recovered_at = ?,
                    detection_recovery_reason = ?,
                    investigation_summary = ?,
                    suspected_cause = ?,
                    mitigation_summary = ?,
                    merged_into_incident_id = ?,
                    acknowledged_at = ?,
                    acknowledged_by = ?,
                    investigation_started_at = ?,
                    mitigated_at = ?,
                    resolved_at = ?,
                    last_activity_at = ?,
                    reopen_count = ?,
                    updated_at = ?,
                    version = version + 1
                WHERE id = ?
                  AND project_id = ?
                  AND version = ?
                RETURNING version
                """,
                (rs, rowNum) -> rs.getLong("version"),
                i.getTitle(),
                i.getDescription(),
                i.getStatus().name(),
                i.getSeverity().name(),
                i.getAssignedTo(),
                toUtc(i.getDetectionRecoveredAt()),
                i.getDetectionRecoveryReason(),
                i.getInvestigationSummary(),
                i.getSuspectedCause(),
                i.getMitigationSummary(),
                i.getMergedIntoIncidentId(),
                toUtc(i.getAcknowledgedAt()),
                i.getAcknowledgedBy(),
                toUtc(i.getInvestigationStartedAt()),
                toUtc(i.getMitigatedAt()),
                toUtc(i.getResolvedAt()),
                toUtc(i.getLastActivityAt()),
                i.getReopenCount(),
                toUtc(i.getUpdatedAt()),
                i.getId().value(),
                i.getProjectId(),
                expectedVersion
        );
        if (newVersions.isEmpty()) {
            throw new IncidentVersionConflictException("Incident was modified concurrently; please reload and retry");
        }
        return withVersion(i, newVersions.getFirst());
    }

    @Override
    public Optional<Incident> findByIdAndProjectId(UUID incidentId, UUID projectId) {
        String sql = "SELECT " + COLUMNS + " FROM incidents WHERE id = ? AND project_id = ?";
        return jdbcTemplate.query(sql, this::mapIncident, incidentId, projectId).stream().findFirst();
    }

    @Override
    public Optional<Incident> findByPrimaryEpisodeId(UUID episodeId) {
        String sql = "SELECT " + COLUMNS + " FROM incidents WHERE primary_detection_episode_id = ?";
        return jdbcTemplate.query(sql, this::mapIncident, episodeId).stream().findFirst();
    }

    @Override
    public Optional<Incident> findByManualIdempotencyKey(UUID projectId, String idempotencyKey) {
        String sql = "SELECT " + COLUMNS + " FROM incidents WHERE project_id = ? AND manual_idempotency_key = ?";
        return jdbcTemplate.query(sql, this::mapIncident, projectId, idempotencyKey).stream().findFirst();
    }

    @Override
    public List<Incident> findTwoLockedOrderedById(UUID projectId, UUID firstIncidentId, UUID secondIncidentId) {
        String sql = "SELECT " + COLUMNS + """
                 FROM incidents
                WHERE project_id = ?
                  AND id IN (?, ?)
                ORDER BY id ASC
                FOR UPDATE
                """;
        return jdbcTemplate.query(sql, this::mapIncident, projectId, firstIncidentId, secondIncidentId);
    }

    @Override
    public SearchPageResult search(ListIncidentsQuery q, Instant afterTimestamp, UUID afterId) {
        String sortBy = (q.sortBy() == null || q.sortBy().isBlank()) ? "createdAt" : q.sortBy().trim();
        String sortCol = ALLOWED_SORT_COLUMNS.get(sortBy);
        if (sortCol == null) {
            throw new InvalidIncidentInputException("Unsupported sortBy field: " + sortBy);
        }
        String sortDir = (q.sortDirection() != null && "ASC".equalsIgnoreCase(q.sortDirection().trim()))
                ? "ASC"
                : "DESC";

        StringBuilder where = new StringBuilder(" WHERE i.project_id = :projectId");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", q.projectId());

        if (q.status() != null) {
            where.append(" AND i.status = :status");
            params.addValue("status", q.status().name());
        }
        if (q.severity() != null) {
            where.append(" AND i.severity = :severity");
            params.addValue("severity", q.severity().name());
        }
        if (q.serviceId() != null) {
            where.append(" AND i.service_id = :serviceId");
            params.addValue("serviceId", q.serviceId());
        }
        if (q.environment() != null && !q.environment().isBlank()) {
            where.append(" AND i.environment = :environment");
            params.addValue("environment", q.environment().trim().toUpperCase(Locale.ROOT));
        }
        if (Boolean.TRUE.equals(q.unassignedOnly())) {
            where.append(" AND i.assigned_to IS NULL");
        } else if (q.assignedTo() != null) {
            where.append(" AND i.assigned_to = :assignedTo");
            params.addValue("assignedTo", q.assignedTo());
        }
        if (q.source() != null) {
            where.append(" AND i.source = :source");
            params.addValue("source", q.source().name());
        }
        if (q.detectionRuleId() != null) {
            where.append(" AND i.detection_rule_id = :detectionRuleId");
            params.addValue("detectionRuleId", q.detectionRuleId());
        }
        if (q.createdFrom() != null) {
            where.append(" AND i.created_at >= :createdFrom");
            params.addValue("createdFrom", toUtc(q.createdFrom()));
        }
        if (q.createdTo() != null) {
            where.append(" AND i.created_at <= :createdTo");
            params.addValue("createdTo", toUtc(q.createdTo()));
        }
        if (q.resolvedFrom() != null) {
            where.append(" AND i.resolved_at >= :resolvedFrom");
            params.addValue("resolvedFrom", toUtc(q.resolvedFrom()));
        }
        if (q.resolvedTo() != null) {
            where.append(" AND i.resolved_at <= :resolvedTo");
            params.addValue("resolvedTo", toUtc(q.resolvedTo()));
        }
        if (q.reference() != null && !q.reference().isBlank()) {
            where.append(" AND UPPER(i.incident_reference) = :reference");
            params.addValue("reference", q.reference().trim().toUpperCase(Locale.ROOT));
        }
        if (q.keyword() != null && !q.keyword().isBlank()) {
            String escaped = q.keyword().trim()
                    .toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            where.append(" AND LOWER(i.title) LIKE :keyword ESCAPE '\\'");
            params.addValue("keyword", "%" + escaped + "%");
        }
        if (Boolean.TRUE.equals(q.reopenedOnly())) {
            where.append(" AND i.reopen_count > 0");
        }

        Long total = namedJdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incidents i" + where, params, Long.class
        );
        long totalElements = total != null ? total : 0L;

        StringBuilder dataWhere = new StringBuilder(where);
        if (afterTimestamp != null && afterId != null) {
            String op = "ASC".equals(sortDir) ? ">" : "<";
            dataWhere.append(" AND (i.created_at ").append(op).append(" :afterTs OR (i.created_at = :afterTs AND i.id ")
                    .append(op).append(" :afterId))");
            params.addValue("afterTs", toUtc(afterTimestamp));
            params.addValue("afterId", afterId);
        }

        int offset = (afterTimestamp != null) ? 0 : q.page() * q.limit();
        params.addValue("limitPlusOne", q.limit() + 1);
        params.addValue("offset", offset);

        String dataSql = "SELECT " + COLUMNS + " FROM incidents i"
                + dataWhere
                + " ORDER BY " + sortCol + " " + sortDir + ", i.id " + sortDir
                + " LIMIT :limitPlusOne OFFSET :offset";

        List<Incident> fetched = namedJdbcTemplate.query(dataSql, params, this::mapIncident);
        boolean hasMore = fetched.size() > q.limit();
        List<Incident> items = hasMore ? fetched.subList(0, q.limit()) : fetched;
        return new SearchPageResult(items, totalElements, hasMore);
    }

    @Override
    public boolean linkDetectionEpisodeIfAbsent(IncidentDetectionLink link) {
        int rows = jdbcTemplate.update(
                """
                INSERT INTO incident_detection_links (
                    id, incident_id, detection_candidate_id, detection_episode_id,
                    detection_rule_id, rule_revision, fingerprint, associated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (detection_episode_id) DO NOTHING
                """,
                link.id(), link.incidentId(), link.detectionCandidateId(), link.detectionEpisodeId(),
                link.detectionRuleId(), link.ruleRevision(), link.fingerprint(), toUtc(link.associatedAt())
        );
        return rows > 0;
    }

    @Override
    public List<IncidentDetectionLink> findDetectionLinksByIncidentId(UUID incidentId) {
        return jdbcTemplate.query(
                """
                SELECT id, incident_id, detection_candidate_id, detection_episode_id,
                       detection_rule_id, rule_revision, fingerprint, associated_at
                FROM incident_detection_links
                WHERE incident_id = ?
                ORDER BY associated_at DESC
                """,
                (rs, rowNum) -> new IncidentDetectionLink(
                        rs.getObject("id", UUID.class),
                        rs.getObject("incident_id", UUID.class),
                        rs.getObject("detection_candidate_id", UUID.class),
                        rs.getObject("detection_episode_id", UUID.class),
                        rs.getObject("detection_rule_id", UUID.class),
                        rs.getObject("rule_revision", Integer.class),
                        rs.getString("fingerprint"),
                        toInstant(rs, "associated_at")
                ),
                incidentId
        );
    }

    @Override
    public int transferDetectionLinks(UUID sourceIncidentId, UUID targetIncidentId) {
        return jdbcTemplate.update(
                "UPDATE incident_detection_links SET incident_id = ? WHERE incident_id = ?",
                targetIncidentId, sourceIncidentId
        );
    }

    @Override
    public void insertAssignmentHistory(IncidentAssignment a) {
        jdbcTemplate.update(
                """
                INSERT INTO incident_assignments (
                    id, incident_id, previous_assignee_id, new_assignee_id, assigned_by, reason, assigned_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                a.id(), a.incidentId(), a.previousAssigneeId(), a.newAssigneeId(),
                a.assignedBy(), a.reason(), toUtc(a.assignedAt())
        );
    }

    @Override
    public List<IncidentAssignment> findAssignmentHistory(UUID incidentId) {
        return jdbcTemplate.query(
                """
                SELECT id, incident_id, previous_assignee_id, new_assignee_id, assigned_by, reason, assigned_at
                FROM incident_assignments
                WHERE incident_id = ?
                ORDER BY assigned_at DESC, id DESC
                """,
                (rs, rowNum) -> new IncidentAssignment(
                        rs.getObject("id", UUID.class),
                        rs.getObject("incident_id", UUID.class),
                        rs.getObject("previous_assignee_id", UUID.class),
                        rs.getObject("new_assignee_id", UUID.class),
                        rs.getObject("assigned_by", UUID.class),
                        rs.getString("reason"),
                        toInstant(rs, "assigned_at")
                ),
                incidentId
        );
    }

    @Override
    public IncidentResponseCycle insertResponseCycle(IncidentResponseCycle c) {
        jdbcTemplate.update(
                """
                INSERT INTO incident_response_cycles (
                    id, incident_id, cycle_number, opened_at, acknowledged_at, mitigated_at, resolved_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                c.id(), c.incidentId(), c.cycleNumber(), toUtc(c.openedAt()),
                toUtc(c.acknowledgedAt()), toUtc(c.mitigatedAt()), toUtc(c.resolvedAt())
        );
        return c;
    }

    @Override
    public Optional<IncidentResponseCycle> findCurrentResponseCycle(UUID incidentId) {
        return jdbcTemplate.query(
                """
                SELECT id, incident_id, cycle_number, opened_at, acknowledged_at, mitigated_at, resolved_at
                FROM incident_response_cycles
                WHERE incident_id = ?
                ORDER BY cycle_number DESC
                LIMIT 1
                """,
                (rs, rowNum) -> new IncidentResponseCycle(
                        rs.getObject("id", UUID.class),
                        rs.getObject("incident_id", UUID.class),
                        rs.getInt("cycle_number"),
                        toInstant(rs, "opened_at"),
                        toInstant(rs, "acknowledged_at"),
                        toInstant(rs, "mitigated_at"),
                        toInstant(rs, "resolved_at")
                ),
                incidentId
        ).stream().findFirst();
    }

    @Override
    public void updateResponseCycle(IncidentResponseCycle c) {
        jdbcTemplate.update(
                """
                UPDATE incident_response_cycles
                SET acknowledged_at = ?,
                    mitigated_at = ?,
                    resolved_at = ?
                WHERE id = ?
                """,
                toUtc(c.acknowledgedAt()), toUtc(c.mitigatedAt()), toUtc(c.resolvedAt()), c.id()
        );
    }

    @Override
    public IncidentResolution insertResolution(IncidentResolution r) {
        jdbcTemplate.update(
                """
                INSERT INTO incident_resolutions (
                    id, incident_id, response_cycle_id, resolution_summary, root_cause,
                    root_cause_status, resolution_category, remediation_actions,
                    prevention_recommendations, follow_up_required, resolved_by, resolved_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                r.id(), r.incidentId(), r.responseCycleId(), r.resolutionSummary(), r.rootCause(),
                r.rootCauseStatus().name(), r.resolutionCategory().name(), r.remediationActions(),
                r.preventionRecommendations(), r.followUpRequired(), r.resolvedBy(), toUtc(r.resolvedAt())
        );
        return r;
    }

    @Override
    public List<IncidentResolution> findResolutionsByIncidentId(UUID incidentId) {
        return jdbcTemplate.query(
                """
                SELECT id, incident_id, response_cycle_id, resolution_summary, root_cause,
                       root_cause_status, resolution_category, remediation_actions,
                       prevention_recommendations, follow_up_required, resolved_by, resolved_at
                FROM incident_resolutions
                WHERE incident_id = ?
                ORDER BY resolved_at DESC, id DESC
                """,
                (rs, rowNum) -> new IncidentResolution(
                        rs.getObject("id", UUID.class),
                        rs.getObject("incident_id", UUID.class),
                        rs.getObject("response_cycle_id", UUID.class),
                        rs.getString("resolution_summary"),
                        rs.getString("root_cause"),
                        RootCauseStatus.valueOf(rs.getString("root_cause_status")),
                        ResolutionCategory.valueOf(rs.getString("resolution_category")),
                        rs.getString("remediation_actions"),
                        rs.getString("prevention_recommendations"),
                        rs.getBoolean("follow_up_required"),
                        rs.getObject("resolved_by", UUID.class),
                        toInstant(rs, "resolved_at")
                ),
                incidentId
        );
    }

    @Override
    public IncidentStatisticsResult computeStatistics(UUID projectId, Instant periodStart, Instant periodEnd) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("startTs", toUtc(periodStart))
                .addValue("endTs", toUtc(periodEnd));

        Map<String, Object> summary = namedJdbcTemplate.queryForMap(
                """
                SELECT
                    COUNT(*) AS total_incidents,
                    COUNT(*) FILTER (WHERE status IN ('OPEN', 'ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED')) AS active_incidents,
                    COUNT(*) FILTER (WHERE status = 'RESOLVED') AS resolved_incidents,
                    COUNT(*) FILTER (WHERE status = 'MERGED') AS merged_incidents,
                    COUNT(*) FILTER (WHERE reopen_count > 0 AND status <> 'MERGED') AS reopened_incidents,
                    COUNT(*) FILTER (WHERE assigned_to IS NULL AND status IN ('OPEN', 'ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED')) AS unassigned_incidents,
                    COUNT(*) FILTER (WHERE source = 'AUTOMATIC' AND status <> 'MERGED' AND first_observed_at IS NOT NULL AND created_at >= first_observed_at) AS detected_samples,
                    AVG(EXTRACT(EPOCH FROM (created_at - first_observed_at)))
                        FILTER (WHERE source = 'AUTOMATIC' AND status <> 'MERGED' AND first_observed_at IS NOT NULL AND created_at >= first_observed_at) AS avg_mttd
                FROM incidents
                WHERE project_id = :projectId
                  AND created_at >= :startTs
                  AND created_at <= :endTs
                """,
                params
        );

        Map<String, Object> cycleStats = namedJdbcTemplate.queryForMap(
                """
                SELECT
                    COUNT(*) FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at) AS ack_samples,
                    AVG(EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)))
                        FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at) AS avg_mtta,
                    COUNT(*) FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at) AS res_samples,
                    AVG(EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)))
                        FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at) AS avg_mttr,
                    COUNT(*) FILTER (WHERE c.mitigated_at IS NOT NULL AND c.mitigated_at >= c.opened_at) AS mit_samples,
                    AVG(EXTRACT(EPOCH FROM (c.mitigated_at - c.opened_at)))
                        FILTER (WHERE c.mitigated_at IS NOT NULL AND c.mitigated_at >= c.opened_at) AS avg_mit,
                    COUNT(*) FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)) < 300) AS ack_lt_5m,
                    COUNT(*) FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)) >= 300 AND EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)) <= 900) AS ack_5m_15m,
                    COUNT(*) FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)) > 900) AS ack_gt_15m,
                    COUNT(*) FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)) < 1800) AS res_lt_30m,
                    COUNT(*) FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)) >= 1800 AND EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)) <= 7200) AS res_30m_2h,
                    COUNT(*) FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at AND EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)) > 7200) AS res_gt_2h
                FROM incident_response_cycles c
                JOIN incidents i ON i.id = c.incident_id
                WHERE i.project_id = :projectId
                  AND i.status <> 'MERGED'
                  AND i.created_at >= :startTs
                  AND i.created_at <= :endTs
                """,
                params
        );

        Map<String, Long> bySeverity = queryBreakdown(
                "SELECT severity AS k, COUNT(*) AS v FROM incidents WHERE project_id = :projectId AND created_at >= :startTs AND created_at <= :endTs GROUP BY severity",
                params
        );
        Map<String, Long> byService = queryBreakdown(
                "SELECT s.name AS k, COUNT(*) AS v FROM incidents i JOIN monitored_services s ON s.id = i.service_id WHERE i.project_id = :projectId AND i.created_at >= :startTs AND i.created_at <= :endTs GROUP BY s.name",
                params
        );
        Map<String, Long> byEnvironment = queryBreakdown(
                "SELECT environment AS k, COUNT(*) AS v FROM incidents WHERE project_id = :projectId AND created_at >= :startTs AND created_at <= :endTs GROUP BY environment",
                params
        );

        long totalIncidents = toLong(summary.get("total_incidents"));
        long mergedIncidents = toLong(summary.get("merged_incidents"));
        long reopenedIncidents = toLong(summary.get("reopened_incidents"));
        long nonMergedCount = totalIncidents - mergedIncidents;
        Double recurrencePct = nonMergedCount > 0 ? (reopenedIncidents * 100.0) / nonMergedCount : null;

        return new IncidentStatisticsResult(
                periodStart,
                periodEnd,
                totalIncidents,
                toLong(summary.get("active_incidents")),
                toLong(summary.get("resolved_incidents")),
                mergedIncidents,
                reopenedIncidents,
                toLong(summary.get("unassigned_incidents")),
                toNullableDouble(summary.get("avg_mttd")),
                toLong(summary.get("detected_samples")),
                toNullableDouble(cycleStats.get("avg_mtta")),
                toLong(cycleStats.get("ack_samples")),
                toNullableDouble(cycleStats.get("avg_mttr")),
                toLong(cycleStats.get("res_samples")),
                toNullableDouble(cycleStats.get("avg_mit")),
                toLong(cycleStats.get("mit_samples")),
                recurrencePct,
                bySeverity,
                byService,
                byEnvironment,
                new ResponseTimeDistribution(
                        toLong(cycleStats.get("ack_lt_5m")),
                        toLong(cycleStats.get("ack_5m_15m")),
                        toLong(cycleStats.get("ack_gt_15m")),
                        toLong(cycleStats.get("res_lt_30m")),
                        toLong(cycleStats.get("res_30m_2h")),
                        toLong(cycleStats.get("res_gt_2h"))
                )
        );
    }

    @Override
    public long countAllActiveIncidents() {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incidents WHERE status IN ('OPEN', 'ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED')",
                Long.class
        );
        return cnt != null ? cnt : 0L;
    }

    private Map<String, Long> queryBreakdown(String sql, MapSqlParameterSource params) {
        Map<String, Long> result = new LinkedHashMap<>();
        namedJdbcTemplate.query(sql, params, rs -> {
            String key = rs.getString("k");
            if (key != null) {
                result.put(key, rs.getLong("v"));
            }
        });
        return result;
    }

    private Object[] insertParams(Incident i) {
        return new Object[]{
                i.getId().value(), i.getProjectId(), i.getServiceId(), i.getIncidentReference(),
                i.getTitle(), i.getDescription(), i.getSource().name(), i.getStatus().name(),
                i.getSeverity().name(), i.getOriginalSeverity().name(), i.getEnvironment(), i.getAssignedTo(),
                i.getPrimaryDetectionCandidateId(), i.getPrimaryDetectionEpisodeId(), i.getFingerprint(),
                i.getDetectionRuleId(), i.getDetectionRuleType(), i.getDetectionObservedValue(),
                i.getDetectionThreshold(), i.getDetectionWindowSeconds(), toUtc(i.getDetectionRecoveredAt()),
                i.getDetectionRecoveryReason(), i.getInvestigationSummary(), i.getSuspectedCause(),
                i.getMitigationSummary(), i.getMergedIntoIncidentId(), i.getManualIdempotencyKey(),
                toUtc(i.getFirstObservedAt()), toUtc(i.getCreatedAt()), toUtc(i.getAcknowledgedAt()),
                i.getAcknowledgedBy(), toUtc(i.getInvestigationStartedAt()), toUtc(i.getMitigatedAt()),
                toUtc(i.getResolvedAt()), toUtc(i.getLastActivityAt()), i.getReopenCount(),
                i.getCreatedBy(), toUtc(i.getUpdatedAt()), i.getVersion()
        };
    }

    private Incident mapIncident(ResultSet rs, int rowNum) throws SQLException {
        return new Incident(
                IncidentId.of(rs.getObject("id", UUID.class)),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("incident_reference"),
                rs.getString("title"),
                rs.getString("description"),
                IncidentSource.valueOf(rs.getString("source")),
                IncidentStatus.valueOf(rs.getString("status")),
                IncidentSeverity.valueOf(rs.getString("severity")),
                IncidentSeverity.valueOf(rs.getString("original_severity")),
                rs.getString("environment"),
                rs.getObject("assigned_to", UUID.class),
                rs.getObject("primary_detection_candidate_id", UUID.class),
                rs.getObject("primary_detection_episode_id", UUID.class),
                rs.getString("fingerprint"),
                rs.getObject("detection_rule_id", UUID.class),
                rs.getString("detection_rule_type"),
                rs.getObject("detection_observed_value", Double.class),
                rs.getObject("detection_threshold", Double.class),
                rs.getObject("detection_window_seconds", Integer.class),
                toInstant(rs, "detection_recovered_at"),
                rs.getString("detection_recovery_reason"),
                rs.getString("investigation_summary"),
                rs.getString("suspected_cause"),
                rs.getString("mitigation_summary"),
                rs.getObject("merged_into_incident_id", UUID.class),
                rs.getString("manual_idempotency_key"),
                toInstant(rs, "first_observed_at"),
                toInstant(rs, "created_at"),
                toInstant(rs, "acknowledged_at"),
                rs.getObject("acknowledged_by", UUID.class),
                toInstant(rs, "investigation_started_at"),
                toInstant(rs, "mitigated_at"),
                toInstant(rs, "resolved_at"),
                toInstant(rs, "last_activity_at"),
                rs.getInt("reopen_count"),
                rs.getObject("created_by", UUID.class),
                toInstant(rs, "updated_at"),
                rs.getLong("version")
        );
    }

    private Incident withVersion(Incident i, long newVersion) {
        return new Incident(
                i.getId(), i.getProjectId(), i.getServiceId(), i.getIncidentReference(),
                i.getTitle(), i.getDescription(), i.getSource(), i.getStatus(),
                i.getSeverity(), i.getOriginalSeverity(), i.getEnvironment(), i.getAssignedTo(),
                i.getPrimaryDetectionCandidateId(), i.getPrimaryDetectionEpisodeId(), i.getFingerprint(),
                i.getDetectionRuleId(), i.getDetectionRuleType(), i.getDetectionObservedValue(),
                i.getDetectionThreshold(), i.getDetectionWindowSeconds(), i.getDetectionRecoveredAt(),
                i.getDetectionRecoveryReason(), i.getInvestigationSummary(), i.getSuspectedCause(),
                i.getMitigationSummary(), i.getMergedIntoIncidentId(), i.getManualIdempotencyKey(),
                i.getFirstObservedAt(), i.getCreatedAt(), i.getAcknowledgedAt(), i.getAcknowledgedBy(),
                i.getInvestigationStartedAt(), i.getMitigatedAt(), i.getResolvedAt(),
                i.getLastActivityAt(), i.getReopenCount(), i.getCreatedBy(), i.getUpdatedAt(), newVersion
        );
    }

    private long toLong(Object val) {
        return val instanceof Number n ? n.longValue() : 0L;
    }

    private Double toNullableDouble(Object val) {
        return val instanceof Number n ? n.doubleValue() : null;
    }

    private OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime odt = rs.getObject(col, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
