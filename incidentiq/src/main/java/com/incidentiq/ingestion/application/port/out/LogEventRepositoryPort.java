package com.incidentiq.ingestion.application.port.out;

import com.incidentiq.ingestion.domain.model.LogEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface LogEventRepositoryPort {

    SinglePersistResult insertSingle(LogEvent event);

    BatchPersistResult insertBatch(List<BatchCandidate> candidates);

    int deleteOlderThanBatch(Instant cutoff, int batchSize);

    record SinglePersistResult(boolean inserted, UUID logId, Instant ingestedAt) {
    }

    record BatchCandidate(int originalIndex, LogEvent event) {
    }

    record BatchConflict(int originalIndex, String eventId) {
    }

    record BatchPersistResult(
            int insertedCount,
            int duplicateCount,
            List<BatchConflict> conflicts,
            List<LogEvent> insertedEvents
    ) {
        public BatchPersistResult(int insertedCount, int duplicateCount, List<BatchConflict> conflicts) {
            this(insertedCount, duplicateCount, conflicts, List.of());
        }
    }
}
