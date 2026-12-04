package com.incidentiq.ingestion.application.result;

import java.util.List;

public record CursorPageResult<T>(
        List<T> items,
        String nextCursor,
        boolean hasMore
) {
}
