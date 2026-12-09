package com.incidentiq.incident.infrastructure.web.controller;

import com.incidentiq.incident.application.command.CreateManualIncidentCommand;
import com.incidentiq.incident.application.command.CreateManualIncidentCommand.EvidenceRef;
import com.incidentiq.incident.application.command.ResolveIncidentCommand;
import com.incidentiq.incident.application.command.UpdateIncidentDetailsCommand;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentPageResult;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.ResolutionCategory;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import com.incidentiq.incident.infrastructure.web.dto.request.AssignIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.ChangeSeverityRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.CreateManualIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.ExpectedVersionRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.MitigateIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.ReopenIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.ResolveIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.StartInvestigationRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.UnassignIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.UpdateIncidentDetailsRequest;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentPageResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentStatisticsResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/incidents")
public class IncidentController {

    private final IncidentManagementUseCase incidentManagementUseCase;

    public IncidentController(IncidentManagementUseCase incidentManagementUseCase) {
        this.incidentManagementUseCase = incidentManagementUseCase;
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> createManualIncident(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyHeader,
            @Valid @RequestBody CreateManualIncidentRequest request
    ) {
        String resolvedIdempotency = (request.idempotencyKey() != null && !request.idempotencyKey().isBlank())
                ? request.idempotencyKey()
                : idempotencyHeader;
        List<EvidenceRef> refs = request.evidenceRefs() == null ? List.of() : request.evidenceRefs().stream()
                .map(r -> new EvidenceRef(r.toEvidenceType(), r.sourceResourceId(), r.summary()))
                .toList();

        IncidentResult result = incidentManagementUseCase.createManualIncident(new CreateManualIncidentCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.serviceId(),
                request.title(),
                request.description(),
                request.toSeverity(),
                request.firstObservedAt(),
                resolvedIdempotency,
                refs
        ));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{incidentId}")
                .buildAndExpand(result.id())
                .toUri();
        return ResponseEntity.created(location).body(IncidentResponse.from(result));
    }

    @GetMapping
    public ResponseEntity<IncidentPageResponse> listIncidents(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) UUID assignedTo,
            @RequestParam(required = false) Boolean unassignedOnly,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) UUID detectionRuleId,
            @RequestParam(required = false) Instant createdFrom,
            @RequestParam(required = false) Instant createdTo,
            @RequestParam(required = false) Instant resolvedFrom,
            @RequestParam(required = false) Instant resolvedTo,
            @RequestParam(required = false) String reference,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean reopenedOnly,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int limit
    ) {
        IncidentPageResult result = incidentManagementUseCase.listIncidents(new ListIncidentsQuery(
                projectId,
                UUID.fromString(jwt.getSubject()),
                parseBlankOr(status, IncidentStatus::fromString),
                parseBlankOr(severity, IncidentSeverity::fromString),
                serviceId,
                environment,
                assignedTo,
                unassignedOnly,
                parseBlankOr(source, IncidentSource::fromString),
                detectionRuleId,
                createdFrom,
                createdTo,
                resolvedFrom,
                resolvedTo,
                reference,
                keyword,
                reopenedOnly,
                sortBy,
                sortDirection,
                cursor,
                page,
                limit
        ));
        return ResponseEntity.ok(IncidentPageResponse.from(result));
    }

    @GetMapping("/statistics")
    public ResponseEntity<IncidentStatisticsResponse> getStatistics(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        IncidentStatisticsResult stats = incidentManagementUseCase.getStatistics(
                projectId, UUID.fromString(jwt.getSubject()), from, to
        );
        return ResponseEntity.ok(IncidentStatisticsResponse.from(stats));
    }

    @GetMapping("/{incidentId}")
    public ResponseEntity<IncidentResponse> getIncident(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.getIncident(projectId, incidentId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PatchMapping("/{incidentId}")
    public ResponseEntity<IncidentResponse> updateDetails(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody UpdateIncidentDetailsRequest request
    ) {
        if (request.status() != null) {
            throw new InvalidIncidentInputException(
                    "Direct status updates via PATCH are not allowed; use dedicated lifecycle endpoints"
            );
        }
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.updateDetails(new UpdateIncidentDetailsCommand(
                        projectId,
                        incidentId,
                        UUID.fromString(jwt.getSubject()),
                        request.title(),
                        request.description(),
                        request.investigationSummary(),
                        request.suspectedCause(),
                        request.expectedVersion()
                ))
        ));
    }

    @PostMapping("/{incidentId}/acknowledge")
    public ResponseEntity<IncidentResponse> acknowledge(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestBody(required = false) ExpectedVersionRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.acknowledge(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request != null ? request.expectedVersion() : null
                )
        ));
    }

    @PostMapping("/{incidentId}/assign")
    public ResponseEntity<IncidentResponse> assign(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody AssignIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.assign(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request.assigneeUserId(), request.reason(), request.expectedVersion()
                )
        ));
    }

    @PostMapping("/{incidentId}/unassign")
    public ResponseEntity<IncidentResponse> unassign(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody(required = false) UnassignIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.unassign(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request != null ? request.reason() : null,
                        request != null ? request.expectedVersion() : null
                )
        ));
    }

    @PostMapping("/{incidentId}/investigate")
    public ResponseEntity<IncidentResponse> startInvestigation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody(required = false) StartInvestigationRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.startInvestigation(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request != null ? request.investigationSummary() : null,
                        request != null ? request.suspectedCause() : null,
                        request != null ? request.expectedVersion() : null
                )
        ));
    }

    @PostMapping("/{incidentId}/severity")
    public ResponseEntity<IncidentResponse> changeSeverity(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody ChangeSeverityRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.changeSeverity(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        IncidentSeverity.fromString(request.severity()),
                        request.reason(),
                        request.expectedVersion()
                )
        ));
    }

    @PostMapping("/{incidentId}/mitigate")
    public ResponseEntity<IncidentResponse> mitigate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody MitigateIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.mitigate(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request.summary(), request.expectedVersion()
                )
        ));
    }

    @PostMapping("/{incidentId}/resolve")
    public ResponseEntity<IncidentResponse> resolve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody ResolveIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.resolve(new ResolveIncidentCommand(
                        projectId,
                        incidentId,
                        UUID.fromString(jwt.getSubject()),
                        request.summary(),
                        request.rootCause(),
                        RootCauseStatus.fromString(request.rootCauseStatus()),
                        ResolutionCategory.fromString(request.resolutionCategory()),
                        request.remediationActions(),
                        request.preventionRecommendations(),
                        Boolean.TRUE.equals(request.followUpRequired()),
                        request.expectedVersion()
                ))
        ));
    }

    @PostMapping("/{incidentId}/reopen")
    public ResponseEntity<IncidentResponse> reopen(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody ReopenIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentManagementUseCase.reopen(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()),
                        request.reason(), request.expectedVersion()
                )
        ));
    }

    private <T> T parseBlankOr(String raw, java.util.function.Function<String, T> mapper) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return mapper.apply(raw);
    }
}
