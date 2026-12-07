package com.incidentiq.incident.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.incident.application.command.SavePostmortemCommand;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase;
import com.incidentiq.incident.domain.model.IncidentComment;
import com.incidentiq.incident.domain.model.IncidentCommentType;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import com.incidentiq.incident.infrastructure.web.dto.request.AddCommentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.AttachEvidenceRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.EditCommentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.LinkIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.MergeIncidentRequest;
import com.incidentiq.incident.infrastructure.web.dto.request.SavePostmortemRequest;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentAssignmentResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentCommentResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentEvidenceResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentPostmortemResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentRelationshipResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentResolutionResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentResponse;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentTimelineResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/incidents")
public class IncidentCollaborationController {

    private final IncidentCollaborationUseCase collaborationUseCase;

    public IncidentCollaborationController(IncidentCollaborationUseCase collaborationUseCase) {
        this.collaborationUseCase = collaborationUseCase;
    }

    @GetMapping("/{incidentId}/timeline")
    public ResponseEntity<IncidentTimelineResponse> listTimeline(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(IncidentTimelineResponse.from(
                collaborationUseCase.listTimeline(
                        projectId, incidentId, UUID.fromString(jwt.getSubject()), cursor, page, size
                )
        ));
    }

    @GetMapping("/{incidentId}/assignments")
    public ResponseEntity<List<IncidentAssignmentResponse>> listAssignments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId
    ) {
        return ResponseEntity.ok(
                collaborationUseCase.listAssignments(projectId, incidentId, UUID.fromString(jwt.getSubject()))
                        .stream()
                        .map(IncidentAssignmentResponse::from)
                        .toList()
        );
    }

    @GetMapping("/{incidentId}/relationships")
    public ResponseEntity<List<IncidentRelationshipResponse>> listRelationships(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId
    ) {
        return ResponseEntity.ok(
                collaborationUseCase.listRelationships(projectId, incidentId, UUID.fromString(jwt.getSubject()))
                        .stream()
                        .map(IncidentRelationshipResponse::from)
                        .toList()
        );
    }

    @GetMapping("/{incidentId}/comments")
    public ResponseEntity<PagedResponse<IncidentCommentResponse>> listComments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        PagedResponse<IncidentComment> result = collaborationUseCase.listComments(
                projectId, incidentId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                result.content().stream().map(IncidentCommentResponse::from).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages(),
                result.first(), result.last()
        ));
    }

    @PostMapping("/{incidentId}/comments")
    public ResponseEntity<IncidentCommentResponse> addComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody AddCommentRequest request
    ) {
        IncidentCommentType type = (request.commentType() == null || request.commentType().isBlank())
                ? IncidentCommentType.COMMENT
                : IncidentCommentType.fromString(request.commentType());
        IncidentComment created = collaborationUseCase.addComment(
                projectId, incidentId, UUID.fromString(jwt.getSubject()), type, request.content()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{commentId}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(IncidentCommentResponse.from(created));
    }

    @PatchMapping("/{incidentId}/comments/{commentId}")
    public ResponseEntity<IncidentCommentResponse> editComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID commentId,
            @Valid @RequestBody EditCommentRequest request
    ) {
        return ResponseEntity.ok(IncidentCommentResponse.from(
                collaborationUseCase.editComment(
                        projectId, incidentId, commentId, UUID.fromString(jwt.getSubject()),
                        request.content(), request.expectedVersion()
                )
        ));
    }

    @DeleteMapping("/{incidentId}/comments/{commentId}")
    public ResponseEntity<IncidentCommentResponse> redactComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @PathVariable UUID commentId
    ) {
        return ResponseEntity.ok(IncidentCommentResponse.from(
                collaborationUseCase.redactComment(projectId, incidentId, commentId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @GetMapping("/{incidentId}/evidence")
    public ResponseEntity<List<IncidentEvidenceResponse>> listEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        List<IncidentEvidence> items = collaborationUseCase.listEvidence(
                projectId, incidentId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(items.stream().map(IncidentEvidenceResponse::from).toList());
    }

    @PostMapping("/{incidentId}/evidence")
    public ResponseEntity<IncidentEvidenceResponse> attachEvidence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody AttachEvidenceRequest request
    ) {
        IncidentEvidence attached = collaborationUseCase.attachEvidence(
                projectId,
                incidentId,
                UUID.fromString(jwt.getSubject()),
                IncidentEvidenceType.fromString(request.evidenceType()),
                request.sourceResourceId(),
                request.summary(),
                request.sourceTimestamp()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{evidenceId}")
                .buildAndExpand(attached.id())
                .toUri();
        return ResponseEntity.created(location).body(IncidentEvidenceResponse.from(attached));
    }

    @GetMapping("/{incidentId}/resolutions")
    public ResponseEntity<List<IncidentResolutionResponse>> listResolutions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId
    ) {
        return ResponseEntity.ok(
                collaborationUseCase.listResolutions(projectId, incidentId, UUID.fromString(jwt.getSubject()))
                        .stream()
                        .map(IncidentResolutionResponse::from)
                        .toList()
        );
    }

    @GetMapping("/{incidentId}/postmortem")
    public ResponseEntity<IncidentPostmortemResponse> getPostmortem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId
    ) {
        return ResponseEntity.ok(IncidentPostmortemResponse.from(
                collaborationUseCase.getPostmortem(projectId, incidentId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PutMapping("/{incidentId}/postmortem")
    public ResponseEntity<IncidentPostmortemResponse> savePostmortem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody SavePostmortemRequest request
    ) {
        return ResponseEntity.ok(IncidentPostmortemResponse.from(
                collaborationUseCase.savePostmortem(new SavePostmortemCommand(
                        projectId,
                        incidentId,
                        UUID.fromString(jwt.getSubject()),
                        request.summary(),
                        request.impactDescription(),
                        request.rootCause(),
                        request.contributingFactors(),
                        request.detectionEffectiveness(),
                        request.mitigationActions(),
                        request.resolutionActions(),
                        request.lessonsLearned(),
                        request.preventiveActions(),
                        request.followUpOwner(),
                        request.followUpDueDate(),
                        PostmortemStatus.fromString(request.status()),
                        request.expectedVersion()
                ))
        ));
    }

    @PostMapping("/{incidentId}/relationships")
    public ResponseEntity<IncidentRelationshipResponse> linkIncidents(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody LinkIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentRelationshipResponse.from(
                collaborationUseCase.linkIncidents(
                        projectId,
                        incidentId,
                        request.targetIncidentId(),
                        UUID.fromString(jwt.getSubject()),
                        IncidentRelationshipType.fromString(request.relationshipType()),
                        request.reason()
                )
        ));
    }

    @PostMapping("/{incidentId}/merge")
    public ResponseEntity<IncidentResponse> mergeIncidents(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID incidentId,
            @Valid @RequestBody MergeIncidentRequest request
    ) {
        return ResponseEntity.ok(IncidentResponse.from(
                collaborationUseCase.mergeIncidents(
                        projectId,
                        incidentId,
                        request.targetIncidentId(),
                        UUID.fromString(jwt.getSubject()),
                        request.reason(),
                        request.expectedVersion()
                )
        ));
    }
}
