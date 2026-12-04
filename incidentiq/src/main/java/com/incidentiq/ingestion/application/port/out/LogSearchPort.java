package com.incidentiq.ingestion.application.port.out;

import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface LogSearchPort {

    CursorPageResult<LogSummaryResult> search(SearchLogsQuery query, DecodedCursor cursor);

    Optional<LogDetailResult> findByIdAndProjectId(UUID logId, UUID projectId);

    record DecodedCursor(Instant occurredAt, UUID id) {
    }
}
