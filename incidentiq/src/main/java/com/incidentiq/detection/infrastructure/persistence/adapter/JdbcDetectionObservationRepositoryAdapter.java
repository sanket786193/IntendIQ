package com.incidentiq.detection.infrastructure.persistence.adapter;

import com.incidentiq.detection.application.port.out.DetectionObservationRepositoryPort;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Exact half-open {@code (windowStart, windowEnd]} PostgreSQL observation repository
 * supporting idempotent insertion per {@code dedup_key} (log ID or HTTP request ID).
 */
@Component
public class JdbcDetectionObservationRepositoryAdapter implements DetectionObservationRepositoryPort {

    private static final String INSERT_SQL = """
            INSERT INTO detection_observations (
                rule_id, rule_revision, grouping_fingerprint, dedup_key,
                project_id, service_id, environment, source_log_id, source_event_id,
                sanitized_summary, occurred_at, is_sample, is_error, is_latency_violation, duration_ms
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (rule_id, rule_revision, grouping_fingerprint, dedup_key) DO NOTHING
            RETURNING dedup_key
            """;

    private static final String AGGREGATE_SQL = """
            SELECT
                COALESCE(SUM(CASE WHEN is_sample THEN 1 ELSE 0 END), 0) AS total_samples,
                COALESCE(SUM(CASE WHEN is_error THEN 1 ELSE 0 END), 0) AS error_count,
                COALESCE(SUM(CASE WHEN is_latency_violation THEN 1 ELSE 0 END), 0) AS latency_violations,
                MAX(duration_ms) AS max_duration_ms
            FROM detection_observations
            WHERE rule_id = ?
              AND rule_revision = ?
              AND grouping_fingerprint = ?
              AND occurred_at > ?
              AND occurred_at <= ?
            """;

    private static final String EVIDENCE_SQL = """
            SELECT source_log_id, source_event_id, sanitized_summary, occurred_at, is_error, is_latency_violation
            FROM detection_observations
            WHERE rule_id = ?
              AND rule_revision = ?
              AND grouping_fingerprint = ?
              AND occurred_at > ?
              AND occurred_at <= ?
              AND (is_error = TRUE OR is_latency_violation = TRUE)
            ORDER BY occurred_at DESC
            LIMIT ?
            """;

    private static final String RECENT_ACTIVITY_SQL = """
            SELECT 1
            FROM detection_observations
            WHERE rule_id = ?
              AND project_id = ?
              AND service_id = ?
              AND environment = ?
              AND occurred_at > ?
              AND occurred_at <= ?
              AND is_sample = TRUE
            LIMIT 1
            """;

    private static final String CLEANUP_BATCH_SQL = """
            DELETE FROM detection_observations
            WHERE (rule_id, rule_revision, grouping_fingerprint, dedup_key) IN (
                SELECT rule_id, rule_revision, grouping_fingerprint, dedup_key
                FROM detection_observations
                WHERE occurred_at < ?
                ORDER BY occurred_at ASC
                LIMIT ?
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcDetectionObservationRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean insertIfAbsent(
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint,
            String dedupKey,
            UUID projectId,
            UUID serviceId,
            String environment,
            UUID sourceLogId,
            String sourceEventId,
            String sanitizedSummary,
            Instant occurredAt,
            boolean isSample,
            boolean isError,
            boolean isLatencyViolation,
            Long durationMs
    ) {
        List<String> inserted = jdbcTemplate.query(
                INSERT_SQL,
                (rs, rowNum) -> rs.getString("dedup_key"),
                ruleId, ruleRevision, groupingFingerprint, dedupKey,
                projectId, serviceId, environment, sourceLogId, sourceEventId,
                sanitizedSummary, toUtc(occurredAt), isSample, isError, isLatencyViolation, durationMs
        );
        return !inserted.isEmpty();
    }

    @Override
    public DetectionWindow aggregateWindow(
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint,
            Instant windowStart,
            Instant windowEnd,
            int maxEvidenceSnapshots
    ) {
        OffsetDateTime startUtc = toUtc(windowStart);
        OffsetDateTime endUtc = toUtc(windowEnd);

        AggRow agg = jdbcTemplate.queryForObject(
                AGGREGATE_SQL,
                (rs, rowNum) -> new AggRow(
                        rs.getInt("total_samples"),
                        rs.getInt("error_count"),
                        rs.getInt("latency_violations"),
                        rs.getObject("max_duration_ms") != null ? rs.getLong("max_duration_ms") : null
                ),
                ruleId, ruleRevision, groupingFingerprint, startUtc, endUtc
        );

        int matching = agg != null ? agg.errorCount() : 0;
        int latencyViolations = agg != null ? agg.latencyViolations() : 0;

        List<EvidenceSnapshot> evidence = (matching > 0 || latencyViolations > 0)
                ? jdbcTemplate.query(
                EVIDENCE_SQL,
                (rs, rowNum) -> new EvidenceSnapshot(
                        rs.getObject("source_log_id", UUID.class),
                        rs.getString("source_event_id"),
                        rs.getBoolean("is_latency_violation") ? "LATENCY_VIOLATION" : "ERROR_MATCH",
                        rs.getString("sanitized_summary"),
                        rs.getObject("occurred_at", OffsetDateTime.class).toInstant()
                ),
                ruleId, ruleRevision, groupingFingerprint, startUtc, endUtc, maxEvidenceSnapshots
        )
                : List.of();

        return new DetectionWindow(
                windowStart,
                windowEnd,
                agg != null ? agg.totalSamples() : 0,
                matching,
                latencyViolations,
                agg != null ? agg.maxDurationMs() : null,
                evidence
        );
    }

    @Override
    public boolean hasRecentServiceActivity(
            UUID ruleId,
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant windowStart,
            Instant windowEnd
    ) {
        List<Integer> rows = jdbcTemplate.query(
                RECENT_ACTIVITY_SQL,
                (rs, rowNum) -> rs.getInt(1),
                ruleId, projectId, serviceId, environment, toUtc(windowStart), toUtc(windowEnd)
        );
        return !rows.isEmpty();
    }

    @Override
    public int deleteOlderThanBatch(Instant cutoff, int batchSize) {
        return jdbcTemplate.update(CLEANUP_BATCH_SQL, toUtc(cutoff), batchSize);
    }

    private OffsetDateTime toUtc(Instant i) {
        return OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
    }

    private record AggRow(int totalSamples, int errorCount, int latencyViolations, Long maxDurationMs) {
    }
}
