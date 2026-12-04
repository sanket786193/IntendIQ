package com.incidentiq.ingestion.infrastructure.web.dto.response;

import com.incidentiq.ingestion.application.result.CursorPageResult;
import java.util.List;

public record LogCursorPageResponse<T>(
        List<T> items,
        String nextCursor,
        boolean hasMore
) {
    public static <S, T> LogCursorPageResponse<T> from(
            CursorPageResult<S> source,
            java.util.function.Function<S, T> mapper
    ) {
        return new LogCursorPageResponse<>(
                source.items().stream().map(mapper).toList(),
                source.nextCursor(),
                source.hasMore()
        );
    }
}
