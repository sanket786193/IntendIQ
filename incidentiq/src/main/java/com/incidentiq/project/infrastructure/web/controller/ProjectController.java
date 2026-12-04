package com.incidentiq.project.infrastructure.web.controller;

import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.command.CreateProjectCommand;
import com.incidentiq.project.application.command.UpdateProjectCommand;
import com.incidentiq.project.application.port.in.ArchiveProjectUseCase;
import com.incidentiq.project.application.port.in.CreateProjectUseCase;
import com.incidentiq.project.application.port.in.GetProjectUseCase;
import com.incidentiq.project.application.port.in.ListProjectAuditLogsUseCase;
import com.incidentiq.project.application.port.in.ListProjectsUseCase;
import com.incidentiq.project.application.port.in.RestoreProjectUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectUseCase;
import com.incidentiq.project.application.query.ListProjectsQuery;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.project.infrastructure.web.dto.request.CreateProjectRequest;
import com.incidentiq.project.infrastructure.web.dto.request.UpdateProjectRequest;
import com.incidentiq.project.infrastructure.web.dto.response.ProjectAuditLogResponse;
import com.incidentiq.project.infrastructure.web.dto.response.ProjectResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final CreateProjectUseCase createProjectUseCase;
    private final GetProjectUseCase getProjectUseCase;
    private final ListProjectsUseCase listProjectsUseCase;
    private final UpdateProjectUseCase updateProjectUseCase;
    private final ArchiveProjectUseCase archiveProjectUseCase;
    private final RestoreProjectUseCase restoreProjectUseCase;
    private final ListProjectAuditLogsUseCase listProjectAuditLogsUseCase;

    public ProjectController(
            CreateProjectUseCase createProjectUseCase,
            GetProjectUseCase getProjectUseCase,
            ListProjectsUseCase listProjectsUseCase,
            UpdateProjectUseCase updateProjectUseCase,
            ArchiveProjectUseCase archiveProjectUseCase,
            RestoreProjectUseCase restoreProjectUseCase,
            ListProjectAuditLogsUseCase listProjectAuditLogsUseCase
    ) {
        this.createProjectUseCase = createProjectUseCase;
        this.getProjectUseCase = getProjectUseCase;
        this.listProjectsUseCase = listProjectsUseCase;
        this.updateProjectUseCase = updateProjectUseCase;
        this.archiveProjectUseCase = archiveProjectUseCase;
        this.restoreProjectUseCase = restoreProjectUseCase;
        this.listProjectAuditLogsUseCase = listProjectAuditLogsUseCase;
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateProjectRequest request
    ) {
        ProjectResult result = createProjectUseCase.create(new CreateProjectCommand(
                UUID.fromString(jwt.getSubject()),
                request.name(),
                request.description()
        ));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{projectId}")
                .buildAndExpand(result.id())
                .toUri();
        return ResponseEntity.created(location).body(ProjectResponse.from(result));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ProjectResponse>> listProjects(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        PagedResponse<ProjectResult> result = listProjectsUseCase.listProjects(new ListProjectsQuery(
                UUID.fromString(jwt.getSubject()),
                status,
                search,
                page,
                size,
                sortBy,
                sortDirection
        ));
        PagedResponse<ProjectResponse> response = new PagedResponse<>(
                result.content().stream().map(ProjectResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages(),
                result.first(),
                result.last()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> getProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        ProjectResult result = getProjectUseCase.getProject(projectId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ProjectResponse.from(result));
    }

    @PatchMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> updateProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRequest request
    ) {
        ProjectResult result = updateProjectUseCase.update(new UpdateProjectCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.name(),
                request.description()
        ));
        return ResponseEntity.ok(ProjectResponse.from(result));
    }

    @PostMapping("/{projectId}/archive")
    public ResponseEntity<ProjectResponse> archiveProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        ProjectResult result = archiveProjectUseCase.archive(projectId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ProjectResponse.from(result));
    }

    @PostMapping("/{projectId}/restore")
    public ResponseEntity<ProjectResponse> restoreProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        ProjectResult result = restoreProjectUseCase.restore(projectId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ProjectResponse.from(result));
    }

    @GetMapping("/{projectId}/audit-logs")
    public ResponseEntity<PagedResponse<ProjectAuditLogResponse>> listProjectAuditLogs(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        PagedResponse<ResourceAuditRecord> result = listProjectAuditLogsUseCase.listAuditLogs(
                projectId, UUID.fromString(jwt.getSubject()), page, size
        );
        PagedResponse<ProjectAuditLogResponse> response = new PagedResponse<>(
                result.content().stream().map(ProjectAuditLogResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages(),
                result.first(),
                result.last()
        );
        return ResponseEntity.ok(response);
    }
}
