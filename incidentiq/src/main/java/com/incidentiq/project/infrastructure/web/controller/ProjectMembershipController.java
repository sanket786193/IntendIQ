package com.incidentiq.project.infrastructure.web.controller;

import com.incidentiq.project.application.command.AddProjectMemberCommand;
import com.incidentiq.project.application.command.RemoveProjectMemberCommand;
import com.incidentiq.project.application.command.TransferProjectOwnershipCommand;
import com.incidentiq.project.application.command.UpdateProjectMemberRoleCommand;
import com.incidentiq.project.application.port.in.AddProjectMemberUseCase;
import com.incidentiq.project.application.port.in.ListProjectMembersUseCase;
import com.incidentiq.project.application.port.in.RemoveProjectMemberUseCase;
import com.incidentiq.project.application.port.in.TransferProjectOwnershipUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectMemberRoleUseCase;
import com.incidentiq.project.application.result.ProjectMemberResult;
import com.incidentiq.project.infrastructure.web.dto.request.AddProjectMemberRequest;
import com.incidentiq.project.infrastructure.web.dto.request.TransferProjectOwnershipRequest;
import com.incidentiq.project.infrastructure.web.dto.request.UpdateProjectMemberRoleRequest;
import com.incidentiq.project.infrastructure.web.dto.response.ProjectMemberResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public class ProjectMembershipController {

    private final ListProjectMembersUseCase listProjectMembersUseCase;
    private final AddProjectMemberUseCase addProjectMemberUseCase;
    private final UpdateProjectMemberRoleUseCase updateProjectMemberRoleUseCase;
    private final RemoveProjectMemberUseCase removeProjectMemberUseCase;
    private final TransferProjectOwnershipUseCase transferProjectOwnershipUseCase;

    public ProjectMembershipController(
            ListProjectMembersUseCase listProjectMembersUseCase,
            AddProjectMemberUseCase addProjectMemberUseCase,
            UpdateProjectMemberRoleUseCase updateProjectMemberRoleUseCase,
            RemoveProjectMemberUseCase removeProjectMemberUseCase,
            TransferProjectOwnershipUseCase transferProjectOwnershipUseCase
    ) {
        this.listProjectMembersUseCase = listProjectMembersUseCase;
        this.addProjectMemberUseCase = addProjectMemberUseCase;
        this.updateProjectMemberRoleUseCase = updateProjectMemberRoleUseCase;
        this.removeProjectMemberUseCase = removeProjectMemberUseCase;
        this.transferProjectOwnershipUseCase = transferProjectOwnershipUseCase;
    }

    @GetMapping("/members")
    public ResponseEntity<List<ProjectMemberResponse>> listMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        List<ProjectMemberResponse> members = listProjectMembersUseCase
                .listMembers(projectId, UUID.fromString(jwt.getSubject()))
                .stream()
                .map(ProjectMemberResponse::from)
                .toList();
        return ResponseEntity.ok(members);
    }

    @PostMapping("/members")
    public ResponseEntity<ProjectMemberResponse> addMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody AddProjectMemberRequest request
    ) {
        ProjectMemberResult result = addProjectMemberUseCase.addMember(new AddProjectMemberCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.email(),
                request.role()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectMemberResponse.from(result));
    }

    @PatchMapping("/members/{userId}")
    public ResponseEntity<ProjectMemberResponse> updateMemberRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateProjectMemberRoleRequest request
    ) {
        ProjectMemberResult result = updateProjectMemberRoleUseCase.updateRole(new UpdateProjectMemberRoleCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                userId,
                request.role()
        ));
        return ResponseEntity.ok(ProjectMemberResponse.from(result));
    }

    @DeleteMapping("/members/{userId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID userId
    ) {
        removeProjectMemberUseCase.removeMember(new RemoveProjectMemberCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                userId
        ));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transfer-ownership")
    public ResponseEntity<Void> transferOwnership(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody TransferProjectOwnershipRequest request
    ) {
        transferProjectOwnershipUseCase.transferOwnership(new TransferProjectOwnershipCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.newOwnerUserId()
        ));
        return ResponseEntity.noContent().build();
    }
}
