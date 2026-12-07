package com.incidentiq.analysis.infrastructure.web.controller;

import com.incidentiq.analysis.application.command.RequestManualInvestigationCommand;
import com.incidentiq.analysis.application.command.SubmitFeedbackCommand;
import com.incidentiq.analysis.application.port.in.AnalysisQueryAndFeedbackUseCase;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase;
import com.incidentiq.analysis.domain.model.FeedbackType;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationType;
import com.incidentiq.analysis.infrastructure.web.dto.request.CancelInvestigationRequest;
import com.incidentiq.analysis.infrastructure.web.dto.request.RequestInvestigationRequest;
import com.incidentiq.analysis.infrastructure.web.dto.request.SubmitFeedbackRequest;
import com.incidentiq.analysis.infrastructure.web.dto.response.AnalysisEvidenceResponse;
import com.incidentiq.analysis.infrastructure.web.dto.response.AnalysisFeedbackResponse;
import com.incidentiq.analysis.infrastructure.web.dto.response.AnalysisResultResponse;
import com.incidentiq.analysis.infrastructure.web.dto.response.InvestigationJobResponse;
import com.incidentiq.common.response.PagedResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/incidents/{incidentId}/analyses")
public class AnalysisController {

    private final RequestInvestigationUseCase requestUseCase;
    private final AnalysisQueryAndFeedbackUseCase queryAndFeedbackUseCase;

    public AnalysisController(
            RequestInvestigationUseCase requestUseCase,
            AnalysisQueryAndFeedbackUseCase queryAndFeedbackUseCase
    ) {
        this.requestUseCase = requestUseCase;
        this.queryAndFeedbackUseCase = queryAndFeedbackUseCase;
    }

    @PostMapping
    public ResponseEntity<InvestigationJobResponse> requestInvestigation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyHeader,
            @Valid @RequestBody(required = false) RequestInvestigationRequest request
    ) {
        String idempotencyKey = (request != null && request.idempotencyKey() != null && !request.idempotencyKey().isBlank())
                ? request.idempotencyKey()
                : idempotencyHeader;
        InvestigationType type = request != null
                ? InvestigationType.fromString(request.investigationType())
                : InvestigationType.ROOT_CAUSE_ANALYSIS;
        boolean includeTimeline = request == null || !Boolean.FALSE.equals(request.includeTimeline());
        boolean includeTraceLogs = request == null || !Boolean.FALSE.equals(request.includeRelatedTraceLogs());
        String reason = request != null ? request.reason() : null;

        InvestigationJob job = requestUseCase.requestManual(new RequestManualInvestigationCommand(
                projectId,
                incidentId,
                UUID.fromString(jwt.getSubject()),
                type,
                includeTimeline,
                includeTraceLogs,
                reason,
                idempotencyKey
        ));
        return ResponseEntity.accepted().body(InvestigationJobResponse.from(job));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AnalysisResultResponse>> listAnalyses(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PagedResponse<InvestigationResult> res = queryAndFeedbackUseCase.listAnalyses(
                projectId, incidentId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(AnalysisResultResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @GetMapping("/{analysisId}")
    public ResponseEntity<AnalysisResultResponse> getAnalysis(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID analysisId
    ) {
        return ResponseEntity.ok(AnalysisResultResponse.from(
                queryAndFeedbackUseCase.getAnalysis(projectId, incidentId, analysisId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @GetMapping("/{analysisId}/evidence")
    public ResponseEntity<List<AnalysisEvidenceResponse>> getAnalysisEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID analysisId
    ) {
        return ResponseEntity.ok(
                queryAndFeedbackUseCase.getAnalysisEvidence(projectId, incidentId, analysisId, UUID.fromString(jwt.getSubject()))
                        .stream()
                        .map(AnalysisEvidenceResponse::from)
                        .toList()
        );
    }

    @PostMapping("/{analysisId}/feedback")
    public ResponseEntity<AnalysisFeedbackResponse> submitFeedback(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID analysisId,
            @Valid @RequestBody SubmitFeedbackRequest request
    ) {
        var created = queryAndFeedbackUseCase.submitFeedback(new SubmitFeedbackCommand(
                projectId,
                incidentId,
                analysisId,
                UUID.fromString(jwt.getSubject()),
                FeedbackType.fromString(request.feedbackType()),
                request.rating(),
                request.rejectedHypothesisId(),
                request.comments()
        ));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{feedbackId}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(AnalysisFeedbackResponse.from(created));
    }

    @GetMapping("/{analysisId}/feedback")
    public ResponseEntity<List<AnalysisFeedbackResponse>> listFeedback(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID analysisId
    ) {
        return ResponseEntity.ok(
                queryAndFeedbackUseCase.listFeedback(projectId, incidentId, analysisId, UUID.fromString(jwt.getSubject()))
                        .stream()
                        .map(AnalysisFeedbackResponse::from)
                        .toList()
        );
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<InvestigationJobResponse> getJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID jobId
    ) {
        return ResponseEntity.ok(InvestigationJobResponse.from(
                requestUseCase.getJob(projectId, incidentId, jobId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/jobs/{jobId}/cancel")
    public ResponseEntity<InvestigationJobResponse> cancelJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID jobId,
            @Valid @RequestBody(required = false) CancelInvestigationRequest request
    ) {
        return ResponseEntity.ok(InvestigationJobResponse.from(
                requestUseCase.cancelJob(
                        projectId, incidentId, jobId, UUID.fromString(jwt.getSubject()),
                        request != null ? request.reason() : null
                )
        ));
    }

    @PostMapping("/jobs/{jobId}/retry")
    public ResponseEntity<InvestigationJobResponse> retryJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID jobId
    ) {
        InvestigationJob retry = requestUseCase.retryJob(
                projectId, incidentId, jobId, UUID.fromString(jwt.getSubject())
        );
        return ResponseEntity.accepted().body(InvestigationJobResponse.from(retry));
    }
}
