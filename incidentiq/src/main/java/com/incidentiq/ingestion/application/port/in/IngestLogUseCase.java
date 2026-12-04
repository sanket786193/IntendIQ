package com.incidentiq.ingestion.application.port.in;

import com.incidentiq.ingestion.application.command.IngestLogCommand;
import com.incidentiq.ingestion.application.result.IngestLogResult;

public interface IngestLogUseCase {

    IngestLogResult ingest(IngestLogCommand command);
}
