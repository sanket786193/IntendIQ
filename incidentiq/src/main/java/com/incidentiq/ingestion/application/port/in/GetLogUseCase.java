package com.incidentiq.ingestion.application.port.in;

import com.incidentiq.ingestion.application.result.LogDetailResult;
import java.util.UUID;

public interface GetLogUseCase {

    LogDetailResult getLog(UUID projectId, UUID logId, UUID actingUserId);
}
