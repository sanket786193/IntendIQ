package com.incidentiq.ingestion.application.command;

import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.util.UUID;

public record IngestLogCommand(
        UUID projectId,
        UUID serviceId,
        String environment,
        RawLogInput log
) {
}
