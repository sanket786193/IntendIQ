package com.incidentiq.detection.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.detection.application.port.in.DetectionManagementUseCase;
import com.incidentiq.detection.application.query.ListDetectionCandidatesQuery;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.infrastructure.web.dto.response.DetectionCandidateResponse;
import com.incidentiq.detection.infrastructure.web.dto.response.DetectionEvidenceResponse;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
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
@RequestMapping("/api/v1/projects/{projectId}/detections")
public class DetectionHistoryController {

    private final DetectionManagementUseCase managementUseCase;

    public DetectionHistoryController(DetectionManagementUseCase managementUseCase) {
        this.managementUseCase = managementUseCase;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<DetectionCandidateResponse>> listDetections(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) UUID ruleId,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String fingerprint,
            @RequestParam(required = false) Instant startTime,
            @RequestParam(required = false) Instant endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        IncidentSeverity parsedSeverity = (severity == null || severity.isBlank())
                ? null : IncidentSeverity.fromString(severity);
        EpisodeState parsedState;
        try {
            parsedState = (state == null || state.isBlank())
                    ? null : EpisodeState.valueOf(state.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidDetectionRuleException("Unsupported episode state: " + state);
        }

        PagedResponse<DetectionCandidateResult> result = managementUseCase.listCandidates(
                new ListDetectionCandidatesQuery(
                        projectId,
                        UUID.fromString(jwt.getSubject()),
                        serviceId,
                        environment,
                        parsedSeverity,
                        ruleId,
                        parsedState,
                        fingerprint,
                        startTime,
                        endTime,
                        page,
                        size
                )
        );
        PagedResponse<DetectionCandidateResponse> mapped = new PagedResponse<>(
                result.content().stream().map(DetectionCandidateResponse::from).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages(),
                result.first(), result.last()
        );
        return ResponseEntity.ok(mapped);
    }

    @GetMapping("/{candidateId}")
    public ResponseEntity<DetectionCandidateResponse> getDetection(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID candidateId
    ) {
        DetectionCandidateResult res = managementUseCase.getCandidate(
                projectId, candidateId, UUID.fromString(jwt.getSubject())
        );
        return ResponseEntity.ok(DetectionCandidateResponse.from(res));
    }

    @GetMapping("/{candidateId}/evidence")
    public ResponseEntity<List<DetectionEvidenceResponse>> getDetectionEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID candidateId
    ) {
        List<DetectionEvidenceResponse> list = managementUseCase
                .getCandidateEvidence(projectId, candidateId, UUID.fromString(jwt.getSubject()))
                .stream()
                .map(DetectionEvidenceResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }
}
