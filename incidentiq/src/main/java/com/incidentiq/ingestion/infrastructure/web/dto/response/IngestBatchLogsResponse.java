package com.incidentiq.ingestion.infrastructure.web.dto.response;

import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult.BatchItemError;
import java.util.List;

public record IngestBatchLogsResponse(
        String batchId,
        int received,
        int inserted,
        int duplicates,
        int rejected,
        List<BatchItemError> errors
) {
    public static IngestBatchLogsResponse from(IngestBatchLogsResult result) {
        return new IngestBatchLogsResponse(
                result.batchId(),
                result.received(),
                result.inserted(),
                result.duplicates(),
                result.rejected(),
                result.errors()
        );
    }
}
