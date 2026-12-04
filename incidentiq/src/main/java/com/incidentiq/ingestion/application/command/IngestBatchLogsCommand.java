package com.incidentiq.ingestion.application.command;

import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.util.List;
import java.util.UUID;

public record IngestBatchLogsCommand(
        UUID projectId,
        UUID serviceId,
        String environment,
        String batchId,
        List<RawLogInput> logs
) {
}
