package com.incidentiq.ingestion.application.port.in;

import com.incidentiq.ingestion.application.command.IngestBatchLogsCommand;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;

public interface IngestBatchLogsUseCase {

    IngestBatchLogsResult ingestBatch(IngestBatchLogsCommand command);
}
