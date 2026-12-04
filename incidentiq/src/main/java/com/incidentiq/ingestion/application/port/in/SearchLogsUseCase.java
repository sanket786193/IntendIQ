package com.incidentiq.ingestion.application.port.in;

import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;

public interface SearchLogsUseCase {

    CursorPageResult<LogSummaryResult> search(SearchLogsQuery query);
}
