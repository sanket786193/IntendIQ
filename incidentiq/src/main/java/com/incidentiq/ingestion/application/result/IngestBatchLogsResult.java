package com.incidentiq.ingestion.application.result;

import java.util.List;

public record IngestBatchLogsResult(
        String batchId,
        int received,
        int inserted,
        int duplicates,
        int rejected,
        List<BatchItemError> errors
) {
    public record BatchItemError(
            int index,
            String eventId,
            String code,
            String message
    ) {
    }
}
