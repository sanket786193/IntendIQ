package com.incidentiq.ingestion.infrastructure.web.controller;

import com.incidentiq.ingestion.application.command.IngestBatchLogsCommand;
import com.incidentiq.ingestion.application.command.IngestLogCommand;
import com.incidentiq.ingestion.application.port.in.IngestBatchLogsUseCase;
import com.incidentiq.ingestion.application.port.in.IngestLogUseCase;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;
import com.incidentiq.ingestion.application.result.IngestLogResult;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import com.incidentiq.ingestion.infrastructure.web.dto.request.IngestBatchLogsRequest;
import com.incidentiq.ingestion.infrastructure.web.dto.request.IngestLogRequest;
import com.incidentiq.ingestion.infrastructure.web.dto.response.IngestBatchLogsResponse;
import com.incidentiq.ingestion.infrastructure.web.dto.response.IngestLogResponse;
import com.incidentiq.security.principal.ServicePrincipal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/logs/ingest")
public class LogIngestionController {

    private final IngestLogUseCase ingestLogUseCase;
    private final IngestBatchLogsUseCase ingestBatchLogsUseCase;

    public LogIngestionController(
            IngestLogUseCase ingestLogUseCase,
            IngestBatchLogsUseCase ingestBatchLogsUseCase
    ) {
        this.ingestLogUseCase = ingestLogUseCase;
        this.ingestBatchLogsUseCase = ingestBatchLogsUseCase;
    }

    @PostMapping
    public ResponseEntity<IngestLogResponse> ingestSingle(
            @AuthenticationPrincipal ServicePrincipal servicePrincipal,
            @RequestBody IngestLogRequest request
    ) {
        IngestLogResult result = ingestLogUseCase.ingest(new IngestLogCommand(
                servicePrincipal.projectId(),
                servicePrincipal.serviceId(),
                servicePrincipal.environment(),
                toRawInput(request)
        ));
        HttpStatus status = result.status() == IngestLogResult.Status.INGESTED
                ? HttpStatus.CREATED
                : HttpStatus.OK;
        return ResponseEntity.status(status).body(IngestLogResponse.from(result));
    }

    @PostMapping("/batch")
    public ResponseEntity<IngestBatchLogsResponse> ingestBatch(
            @AuthenticationPrincipal ServicePrincipal servicePrincipal,
            @RequestBody IngestBatchLogsRequest request
    ) {
        List<RawLogInput> rawLogs = request.logs() == null
                ? List.of()
                : request.logs().stream().map(this::toRawInput).toList();

        IngestBatchLogsResult result = ingestBatchLogsUseCase.ingestBatch(new IngestBatchLogsCommand(
                servicePrincipal.projectId(),
                servicePrincipal.serviceId(),
                servicePrincipal.environment(),
                request.batchId(),
                rawLogs
        ));
        return ResponseEntity.ok(IngestBatchLogsResponse.from(result));
    }

    private RawLogInput toRawInput(IngestLogRequest request) {
        if (request == null) {
            return null;
        }
        return new RawLogInput(
                request.eventId(),
                request.level(),
                request.message(),
                request.loggerName(),
                request.threadName(),
                request.traceId(),
                request.spanId(),
                request.correlationId(),
                request.exceptionType(),
                request.stackTrace(),
                request.serviceVersion(),
                request.occurredAt(),
                request.attributes()
        );
    }
}
