package com.incidentiq.ingestion.infrastructure.web.controller;

import com.incidentiq.ingestion.application.port.in.GetLogUseCase;
import com.incidentiq.ingestion.application.port.in.SearchLogsUseCase;
import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.infrastructure.web.dto.response.LogCursorPageResponse;
import com.incidentiq.ingestion.infrastructure.web.dto.response.LogDetailResponse;
import com.incidentiq.ingestion.infrastructure.web.dto.response.LogSummaryResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public class LogQueryController {

    private final SearchLogsUseCase searchLogsUseCase;
    private final GetLogUseCase getLogUseCase;

    public LogQueryController(SearchLogsUseCase searchLogsUseCase, GetLogUseCase getLogUseCase) {
        this.searchLogsUseCase = searchLogsUseCase;
        this.getLogUseCase = getLogUseCase;
    }

    @GetMapping("/logs")
    public ResponseEntity<LogCursorPageResponse<LogSummaryResponse>> searchProjectLogs(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) Instant startTime,
            @RequestParam(required = false) Instant endTime,
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) String messageKeyword,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "50") int limit
    ) {
        LogLevel parsedLevel = (level == null || level.isBlank()) ? null : LogLevel.fromString(level);
        CursorPageResult<LogSummaryResult> page = searchLogsUseCase.search(new SearchLogsQuery(
                projectId,
                UUID.fromString(jwt.getSubject()),
                serviceId,
                parsedLevel,
                environment,
                startTime,
                endTime,
                traceId,
                correlationId,
                messageKeyword,
                cursor,
                limit
        ));
        return ResponseEntity.ok(LogCursorPageResponse.from(page, LogSummaryResponse::from));
    }

    @GetMapping("/logs/{logId}")
    public ResponseEntity<LogDetailResponse> getLogDetail(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID logId
    ) {
        LogDetailResult detail = getLogUseCase.getLog(projectId, logId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(LogDetailResponse.from(detail));
    }

    @GetMapping("/services/{serviceId}/logs")
    public ResponseEntity<LogCursorPageResponse<LogSummaryResponse>> searchServiceLogs(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) Instant startTime,
            @RequestParam(required = false) Instant endTime,
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) String messageKeyword,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "50") int limit
    ) {
        LogLevel parsedLevel = (level == null || level.isBlank()) ? null : LogLevel.fromString(level);
        CursorPageResult<LogSummaryResult> page = searchLogsUseCase.search(new SearchLogsQuery(
                projectId,
                UUID.fromString(jwt.getSubject()),
                serviceId,
                parsedLevel,
                environment,
                startTime,
                endTime,
                traceId,
                correlationId,
                messageKeyword,
                cursor,
                limit
        ));
        return ResponseEntity.ok(LogCursorPageResponse.from(page, LogSummaryResponse::from));
    }
}
