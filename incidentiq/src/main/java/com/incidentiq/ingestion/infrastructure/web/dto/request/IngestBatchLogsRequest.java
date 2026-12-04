package com.incidentiq.ingestion.infrastructure.web.dto.request;

import java.util.List;

public record IngestBatchLogsRequest(
        String batchId,
        List<IngestLogRequest> logs
) {
    @Override
    public String toString() {
        return "IngestBatchLogsRequest{batchId='" + batchId + "', count=" + (logs != null ? logs.size() : 0) + "}";
    }
}
