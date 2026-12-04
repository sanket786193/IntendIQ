package com.incidentiq.messaging.infrastructure.persistence.adapter;

import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcConsumerReceiptRepositoryAdapter implements ConsumerReceiptRepositoryPort {

    private static final String INSERT_IF_ABSENT_SQL = """
            INSERT INTO consumer_receipts (
                consumer_name, event_id, topic, partition_number, kafka_offset, processed_at
            ) VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (consumer_name, event_id) DO NOTHING
            RETURNING event_id
            """;

    private static final String EXISTS_SQL = """
            SELECT 1
            FROM consumer_receipts
            WHERE consumer_name = ?
              AND event_id = ?
            LIMIT 1
            """;

    private static final String DELETE_OLDER_BATCH_SQL = """
            DELETE FROM consumer_receipts
            WHERE (consumer_name, event_id) IN (
                SELECT consumer_name, event_id
                FROM consumer_receipts
                WHERE processed_at < ?
                ORDER BY processed_at ASC
                LIMIT ?
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcConsumerReceiptRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean recordReceiptIfAbsent(ConsumerReceipt receipt) {
        List<UUID> inserted = jdbcTemplate.query(
                INSERT_IF_ABSENT_SQL,
                (rs, rowNum) -> rs.getObject("event_id", UUID.class),
                receipt.consumerName(),
                receipt.eventId(),
                receipt.topic(),
                receipt.partitionNumber(),
                receipt.kafkaOffset(),
                OffsetDateTime.ofInstant(receipt.processedAt(), ZoneOffset.UTC)
        );
        return !inserted.isEmpty();
    }

    @Override
    public boolean existsByConsumerAndEventId(String consumerName, UUID eventId) {
        List<Integer> rows = jdbcTemplate.query(
                EXISTS_SQL,
                (rs, rowNum) -> rs.getInt(1),
                consumerName,
                eventId
        );
        return !rows.isEmpty();
    }

    @Override
    public int deleteOlderThanBatch(Instant cutoff, int batchSize) {
        return jdbcTemplate.update(
                DELETE_OLDER_BATCH_SQL,
                OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC),
                batchSize
        );
    }
}
