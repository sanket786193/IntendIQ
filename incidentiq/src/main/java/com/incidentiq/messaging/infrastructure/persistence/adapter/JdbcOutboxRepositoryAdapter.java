package com.incidentiq.messaging.infrastructure.persistence.adapter;

import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.domain.exception.OutboxPersistenceException;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Parameterized PostgreSQL repository adapter for the Transactional Outbox using
 * {@code FOR UPDATE SKIP LOCKED} claiming and {@code claim_token} fencing.
 */
@Component
public class JdbcOutboxRepositoryAdapter implements OutboxRepositoryPort {

    private static final String COLUMNS = """
            id, event_type, schema_version, aggregate_type, aggregate_id,
            project_id, service_id, topic, partition_key, payload::text AS payload_text,
            status, attempt_count, next_attempt_at, claimed_by, claim_token,
            claimed_until, created_at, published_at, last_error, replay_count, version, event_sequence
            """;

    private static final String FIND_BY_ID_SQL = "SELECT " + COLUMNS + " FROM outbox_events WHERE id = ?";

    private static final String CLAIM_SQL = """
            WITH next_batch AS (
                SELECT id
                FROM outbox_events
                WHERE status = 'PENDING'
                  AND next_attempt_at <= ?
                ORDER BY created_at ASC
                FOR UPDATE SKIP LOCKED
                LIMIT ?
            )
            UPDATE outbox_events o
            SET status = 'PROCESSING',
                claimed_by = ?,
                claim_token = ?,
                claimed_until = ?,
                version = o.version + 1
            FROM next_batch
            WHERE o.id = next_batch.id
            RETURNING
                o.id, o.event_type, o.schema_version, o.aggregate_type, o.aggregate_id,
                o.project_id, o.service_id, o.topic, o.partition_key, o.payload::text AS payload_text,
                o.status, o.attempt_count, o.next_attempt_at, o.claimed_by, o.claim_token,
                o.claimed_until, o.created_at, o.published_at, o.last_error, o.replay_count, o.version, o.event_sequence
            """;

    private static final String MARK_PUBLISHED_SQL = """
            UPDATE outbox_events
            SET status = 'PUBLISHED',
                published_at = ?,
                claimed_by = NULL,
                claim_token = NULL,
                claimed_until = NULL,
                last_error = NULL,
                version = version + 1
            WHERE id = ?
              AND status = 'PROCESSING'
              AND claim_token = ?
            """;

    private static final String SCHEDULE_RETRY_SQL = """
            UPDATE outbox_events
            SET status = 'PENDING',
                attempt_count = ?,
                next_attempt_at = ?,
                last_error = ?,
                claimed_by = NULL,
                claim_token = NULL,
                claimed_until = NULL,
                version = version + 1
            WHERE id = ?
              AND status = 'PROCESSING'
              AND claim_token = ?
            """;

    private static final String MARK_FAILED_SQL = """
            UPDATE outbox_events
            SET status = 'FAILED',
                attempt_count = ?,
                last_error = ?,
                claimed_by = NULL,
                claim_token = NULL,
                claimed_until = NULL,
                version = version + 1
            WHERE id = ?
              AND status = 'PROCESSING'
              AND claim_token = ?
            """;

    private static final String RECOVER_EXPIRED_CLAIMS_SQL = """
            WITH expired AS (
                SELECT id
                FROM outbox_events
                WHERE status = 'PROCESSING'
                  AND claimed_until < ?
                ORDER BY claimed_until ASC
                FOR UPDATE SKIP LOCKED
                LIMIT ?
            )
            UPDATE outbox_events o
            SET status = CASE WHEN o.attempt_count + 1 >= ? THEN 'FAILED' ELSE 'PENDING' END,
                attempt_count = o.attempt_count + 1,
                next_attempt_at = ?,
                last_error = CASE
                    WHEN o.attempt_count + 1 >= ? THEN 'Publishing lease expired after reaching max attempts'
                    ELSE 'Publishing lease expired; recovered for retry'
                END,
                claimed_by = NULL,
                claim_token = NULL,
                claimed_until = NULL,
                version = o.version + 1
            FROM expired
            WHERE o.id = expired.id
            """;

    private static final String PREPARE_REPLAY_SQL = """
            UPDATE outbox_events
            SET status = 'PENDING',
                attempt_count = 0,
                replay_count = replay_count + 1,
                next_attempt_at = ?,
                last_error = NULL,
                claimed_by = NULL,
                claim_token = NULL,
                claimed_until = NULL,
                version = version + 1
            WHERE id = ?
              AND status = 'FAILED'
              AND replay_count < ?
            RETURNING
                id, event_type, schema_version, aggregate_type, aggregate_id,
                project_id, service_id, topic, partition_key, payload::text AS payload_text,
                status, attempt_count, next_attempt_at, claimed_by, claim_token,
                claimed_until, created_at, published_at, last_error, replay_count, version, event_sequence
            """;

    private static final String DELETE_PUBLISHED_BATCH_SQL = """
            DELETE FROM outbox_events
            WHERE id IN (
                SELECT id
                FROM outbox_events
                WHERE status = 'PUBLISHED'
                  AND published_at < ?
                ORDER BY published_at ASC
                LIMIT ?
            )
            """;

    private static final String QUEUE_STATS_SQL = """
            SELECT status, COUNT(*) AS cnt, MIN(created_at) AS oldest
            FROM outbox_events
            WHERE status IN ('PENDING', 'PROCESSING', 'FAILED')
            GROUP BY status
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcOutboxRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insertIgnoreConflicts(List<OutboxEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        StringBuilder sql = new StringBuilder("""
                INSERT INTO outbox_events (
                    id, event_type, schema_version, aggregate_type, aggregate_id,
                    project_id, service_id, topic, partition_key, payload,
                    status, attempt_count, next_attempt_at, created_at, replay_count, version, event_sequence
                ) VALUES 
                """);
        List<Object> params = new ArrayList<>(events.size() * 17);
        for (int i = 0; i < events.size(); i++) {
            OutboxEvent e = events.get(i);
            if (i > 0) {
                sql.append(", ");
            }
            sql.append("(?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?)");
            params.add(e.id());
            params.add(e.eventType());
            params.add(e.schemaVersion());
            params.add(e.aggregateType());
            params.add(e.aggregateId());
            params.add(e.projectId());
            params.add(e.serviceId());
            params.add(e.topic());
            params.add(e.partitionKey());
            params.add(e.payloadJson());
            params.add(e.status().name());
            params.add(e.attemptCount());
            params.add(toUtc(e.nextAttemptAt()));
            params.add(toUtc(e.createdAt()));
            params.add(e.replayCount());
            params.add(e.version());
            params.add(e.eventSequence());
        }
        sql.append(" ON CONFLICT (aggregate_type, aggregate_id, event_type, event_sequence) DO NOTHING");

        try {
            jdbcTemplate.update(sql.toString(), params.toArray());
        } catch (DataAccessException ex) {
            throw new OutboxPersistenceException("Failed to insert outbox events", ex);
        }
    }

    @Override
    public Optional<OutboxEvent> findById(UUID id) {
        List<OutboxEvent> rows = jdbcTemplate.query(FIND_BY_ID_SQL, this::mapRow, id);
        return rows.stream().findFirst();
    }

    @Override
    public List<OutboxEvent> claimPendingBatch(
            String workerId,
            UUID claimToken,
            Instant now,
            Instant leaseUntil,
            int limit
    ) {
        return jdbcTemplate.query(
                CLAIM_SQL,
                this::mapRow,
                toUtc(now),
                limit,
                workerId,
                claimToken,
                toUtc(leaseUntil)
        );
    }

    @Override
    public boolean markPublished(UUID id, UUID claimToken, Instant publishedAt) {
        return jdbcTemplate.update(MARK_PUBLISHED_SQL, toUtc(publishedAt), id, claimToken) > 0;
    }

    @Override
    public boolean scheduleRetry(
            UUID id,
            UUID claimToken,
            int newAttemptCount,
            Instant nextAttemptAt,
            String sanitizedError
    ) {
        return jdbcTemplate.update(
                SCHEDULE_RETRY_SQL,
                newAttemptCount,
                toUtc(nextAttemptAt),
                sanitizedError,
                id,
                claimToken
        ) > 0;
    }

    @Override
    public boolean markFailed(UUID id, UUID claimToken, int newAttemptCount, String sanitizedError) {
        return jdbcTemplate.update(
                MARK_FAILED_SQL,
                newAttemptCount,
                sanitizedError,
                id,
                claimToken
        ) > 0;
    }

    @Override
    public int recoverExpiredClaims(Instant now, int maxAttempts, int batchSize) {
        return jdbcTemplate.update(
                RECOVER_EXPIRED_CLAIMS_SQL,
                toUtc(now),
                batchSize,
                maxAttempts,
                toUtc(now),
                maxAttempts
        );
    }

    @Override
    public Optional<OutboxEvent> prepareFailedForReplay(UUID id, int maxReplayCount, Instant now) {
        List<OutboxEvent> rows = jdbcTemplate.query(
                PREPARE_REPLAY_SQL,
                this::mapRow,
                toUtc(now),
                id,
                maxReplayCount
        );
        return rows.stream().findFirst();
    }

    @Override
    public int deletePublishedOlderThanBatch(Instant cutoff, int batchSize) {
        return jdbcTemplate.update(DELETE_PUBLISHED_BATCH_SQL, toUtc(cutoff), batchSize);
    }

    @Override
    public QueueStats loadQueueStats() {
        long[] pending = {0};
        long[] processing = {0};
        long[] failed = {0};
        Instant[] oldestPending = {null};

        jdbcTemplate.query(QUEUE_STATS_SQL, rs -> {
            String status = rs.getString("status");
            long count = rs.getLong("cnt");
            OffsetDateTime oldest = rs.getObject("oldest", OffsetDateTime.class);
            switch (status) {
                case "PENDING" -> {
                    pending[0] = count;
                    oldestPending[0] = oldest != null ? oldest.toInstant() : null;
                }
                case "PROCESSING" -> processing[0] = count;
                case "FAILED" -> failed[0] = count;
                default -> { }
            }
        });
        return new QueueStats(pending[0], processing[0], failed[0], oldestPending[0]);
    }

    private OutboxEvent mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new OutboxEvent(
                rs.getObject("id", UUID.class),
                rs.getString("event_type"),
                rs.getInt("schema_version"),
                rs.getString("aggregate_type"),
                rs.getObject("aggregate_id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("topic"),
                rs.getString("partition_key"),
                rs.getString("payload_text"),
                OutboxStatus.valueOf(rs.getString("status")),
                rs.getInt("attempt_count"),
                toInstant(rs.getObject("next_attempt_at", OffsetDateTime.class)),
                rs.getString("claimed_by"),
                rs.getObject("claim_token", UUID.class),
                toInstant(rs.getObject("claimed_until", OffsetDateTime.class)),
                toInstant(rs.getObject("created_at", OffsetDateTime.class)),
                toInstant(rs.getObject("published_at", OffsetDateTime.class)),
                rs.getString("last_error"),
                rs.getInt("replay_count"),
                rs.getLong("version"),
                rs.getLong("event_sequence")
        );
    }

    private OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(OffsetDateTime odt) {
        return odt == null ? null : odt.toInstant();
    }
}
