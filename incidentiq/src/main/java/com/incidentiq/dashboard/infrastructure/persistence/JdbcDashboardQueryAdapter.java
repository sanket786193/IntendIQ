package com.incidentiq.dashboard.infrastructure.persistence;

import com.incidentiq.dashboard.application.port.out.DashboardQueryPort;
import com.incidentiq.dashboard.domain.model.DashboardModels.IncidentTrendPoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.LogVolumePoint;
import com.incidentiq.dashboard.domain.model.DashboardModels.ServiceHealthSummary;
import com.incidentiq.dashboard.domain.model.DashboardTimeRange;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read-only project-scoped SQL aggregation adapter using PostgreSQL {@code date_bin} rollups
 * strictly isolated by {@code project_id} and bounded with result caps.
 */
@Repository
public class JdbcDashboardQueryAdapter implements DashboardQueryPort {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcDashboardQueryAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OverviewSnapshot fetchOverviewSnapshot(UUID projectId, UUID actingUserId, Instant from, Instant to) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("userId", actingUserId)
                .addValue("from", Timestamp.from(from))
                .addValue("to", Timestamp.from(to));

        Map<String, Object> incCounts = jdbc.queryForMap("""
                SELECT
                    COUNT(*) FILTER (WHERE status NOT IN ('RESOLVED', 'MERGED') AND severity = 'CRITICAL') AS crit_active,
                    COUNT(*) FILTER (WHERE status NOT IN ('RESOLVED', 'MERGED') AND severity = 'HIGH') AS high_active
                FROM incidents
                WHERE project_id = :projectId
                """, params);

        Long activeServices = jdbc.queryForObject("""
                SELECT COUNT(*) FROM monitored_services
                WHERE project_id = :projectId AND status = 'ACTIVE'
                """, params, Long.class);

        Map<String, Object> logCounts = jdbc.queryForMap("""
                SELECT
                    COUNT(*) AS total_logs,
                    COUNT(*) FILTER (WHERE level IN ('ERROR', 'FATAL')) AS err_logs
                FROM log_events
                WHERE project_id = :projectId
                  AND occurred_at >= :from
                  AND occurred_at <= :to
                """, params);

        Long unreadNotifs = jdbc.queryForObject("""
                SELECT COUNT(*) FROM notifications
                WHERE project_id = :projectId AND recipient_user_id = :userId AND read_status = 'UNREAD'
                """, params, Long.class);

        return new OverviewSnapshot(
                asLong(incCounts.get("crit_active")),
                asLong(incCounts.get("high_active")),
                activeServices != null ? activeServices : 0L,
                asLong(logCounts.get("total_logs")),
                asLong(logCounts.get("err_logs")),
                unreadNotifs != null ? unreadNotifs : 0L
        );
    }

    @Override
    public List<IncidentTrendPoint> fetchIncidentTrends(
            UUID projectId, DashboardTimeRange range, Instant from, Instant to, UUID serviceId, String environment
    ) {
        String binLiteral = pgIntervalLiteral(range);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("from", Timestamp.from(from))
                .addValue("to", Timestamp.from(to));

        StringBuilder sql = new StringBuilder("""
                SELECT
                    date_bin(INTERVAL '%s', created_at, TIMESTAMPTZ '1970-01-01 00:00:00Z') AS bucket,
                    COUNT(*) AS total_created,
                    COUNT(*) FILTER (WHERE severity = 'CRITICAL') AS critical_count,
                    COUNT(*) FILTER (WHERE severity = 'HIGH') AS high_count,
                    COUNT(*) FILTER (WHERE status = 'RESOLVED') AS resolved_count
                FROM incidents
                WHERE project_id = :projectId
                  AND created_at >= :from
                  AND created_at <= :to
                """.formatted(binLiteral));

        if (serviceId != null) {
            sql.append(" AND service_id = :serviceId");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append(" AND environment = :env");
            params.addValue("env", environment.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" GROUP BY bucket ORDER BY bucket ASC LIMIT 500");

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> new IncidentTrendPoint(
                rs.getTimestamp("bucket").toInstant(),
                rs.getLong("total_created"),
                rs.getLong("critical_count"),
                rs.getLong("high_count"),
                rs.getLong("resolved_count")
        ));
    }

    @Override
    public List<LogVolumePoint> fetchLogVolume(
            UUID projectId, DashboardTimeRange range, Instant from, Instant to, UUID serviceId, String environment
    ) {
        String binLiteral = pgIntervalLiteral(range);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("from", Timestamp.from(from))
                .addValue("to", Timestamp.from(to));

        StringBuilder sql = new StringBuilder("""
                SELECT
                    date_bin(INTERVAL '%s', occurred_at, TIMESTAMPTZ '1970-01-01 00:00:00Z') AS bucket,
                    COUNT(*) AS total_logs,
                    COUNT(*) FILTER (WHERE level = 'ERROR') AS error_logs,
                    COUNT(*) FILTER (WHERE level = 'WARN') AS warn_logs,
                    COUNT(*) FILTER (WHERE level = 'FATAL') AS fatal_logs
                FROM log_events
                WHERE project_id = :projectId
                  AND occurred_at >= :from
                  AND occurred_at <= :to
                """.formatted(binLiteral));

        if (serviceId != null) {
            sql.append(" AND service_id = :serviceId");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append(" AND environment = :env");
            params.addValue("env", environment.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" GROUP BY bucket ORDER BY bucket ASC LIMIT 500");

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> new LogVolumePoint(
                rs.getTimestamp("bucket").toInstant(),
                rs.getLong("total_logs"),
                rs.getLong("error_logs"),
                rs.getLong("warn_logs"),
                rs.getLong("fatal_logs")
        ));
    }

    @Override
    public List<ServiceHealthSummary> fetchServiceSummaries(UUID projectId, Instant from, Instant to) {
        return jdbc.query("""
                WITH inc_counts AS (
                    SELECT service_id, COUNT(*) FILTER (WHERE status NOT IN ('RESOLVED', 'MERGED')) AS active_inc
                    FROM incidents
                    WHERE project_id = :projectId
                    GROUP BY service_id
                ),
                log_counts AS (
                    SELECT service_id,
                           COUNT(*) AS total_logs,
                           COUNT(*) FILTER (WHERE level IN ('ERROR', 'FATAL')) AS err_logs
                    FROM log_events
                    WHERE project_id = :projectId AND occurred_at >= :from AND occurred_at <= :to
                    GROUP BY service_id
                )
                SELECT s.id, s.name, s.environment, s.status,
                       COALESCE(i.active_inc, 0) AS active_incidents,
                       COALESCE(l.total_logs, 0) AS total_logs,
                       COALESCE(l.err_logs, 0) AS err_logs
                FROM monitored_services s
                LEFT JOIN inc_counts i ON i.service_id = s.id
                LEFT JOIN log_counts l ON l.service_id = s.id
                WHERE s.project_id = :projectId AND s.status <> 'ARCHIVED'
                ORDER BY active_incidents DESC, err_logs DESC, s.name ASC
                LIMIT 200
                """,
                Map.of("projectId", projectId, "from", Timestamp.from(from), "to", Timestamp.from(to)),
                (rs, rowNum) -> {
                    long total = rs.getLong("total_logs");
                    long errs = rs.getLong("err_logs");
                    double rate = total > 0 ? Math.round((errs * 10000.0) / total) / 100.0 : 0.0;
                    return new ServiceHealthSummary(
                            rs.getObject("id", UUID.class),
                            rs.getString("name"),
                            rs.getString("environment"),
                            rs.getString("status"),
                            rs.getLong("active_incidents"),
                            total,
                            errs,
                            rate
                    );
                }
        );
    }

    @Override
    public AiFeedbackAndCitationCounts fetchAiFeedbackAndCitationCounts(UUID projectId, Instant from, Instant to) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("from", Timestamp.from(from))
                .addValue("to", Timestamp.from(to));
        Map<String, Object> fb = jdbc.queryForMap("""
                SELECT
                    COUNT(*) FILTER (WHERE feedback_type = 'HELPFUL') AS helpful_cnt,
                    COUNT(*) FILTER (WHERE feedback_type = 'INCORRECT_HYPOTHESIS') AS incorrect_cnt
                FROM analysis_feedback
                WHERE project_id = :projectId AND created_at >= :from AND created_at <= :to
                """, params);

        Long citations = jdbc.queryForObject("""
                SELECT COUNT(*) FROM retrieval_citations
                WHERE project_id = :projectId AND created_at >= :from AND created_at <= :to
                """, params, Long.class);

        return new AiFeedbackAndCitationCounts(
                asLong(fb.get("helpful_cnt")),
                asLong(fb.get("incorrect_cnt")),
                citations != null ? citations : 0L
        );
    }

    private String pgIntervalLiteral(DashboardTimeRange range) {
        return switch (range) {
            case LAST_1H -> "5 minutes";
            case LAST_24H -> "1 hour";
            case LAST_7D -> "6 hours";
            case LAST_30D -> "1 day";
        };
    }

    private long asLong(Object val) {
        return val instanceof Number n ? n.longValue() : 0L;
    }
}
