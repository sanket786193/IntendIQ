package com.incidentiq.analysis.infrastructure.web.controller;

import com.incidentiq.analysis.application.command.UpdateProjectAiSettingsCommand;
import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.infrastructure.web.dto.request.UpdateProjectAiSettingsRequest;
import com.incidentiq.analysis.infrastructure.web.dto.response.ProjectAiSettingsResponse;
import com.incidentiq.analysis.infrastructure.web.dto.response.ProjectAiUsageResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/ai")
public class ProjectAiController {

    private final ProjectAiManagementUseCase projectAiUseCase;

    public ProjectAiController(ProjectAiManagementUseCase projectAiUseCase) {
        this.projectAiUseCase = projectAiUseCase;
    }

    @GetMapping("/settings")
    public ResponseEntity<ProjectAiSettingsResponse> getSettings(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        return ResponseEntity.ok(ProjectAiSettingsResponse.from(
                projectAiUseCase.getSettings(projectId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PutMapping("/settings")
    public ResponseEntity<ProjectAiSettingsResponse> updateSettings(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectAiSettingsRequest request
    ) {
        LlmProvider preferredProvider = (request.preferredProvider() != null && !request.preferredProvider().isBlank())
                ? LlmProvider.fromString(request.preferredProvider())
                : null;
        return ResponseEntity.ok(ProjectAiSettingsResponse.from(
                projectAiUseCase.updateSettings(new UpdateProjectAiSettingsCommand(
                        projectId,
                        UUID.fromString(jwt.getSubject()),
                        request.aiEnabled(),
                        request.autoAnalysisEnabled(),
                        request.eligibleSeverities(),
                        preferredProvider,
                        request.preferredModel(),
                        request.monthlyTokenBudget(),
                        request.maxJobsPerDay()
                ))
        ));
    }

    @GetMapping("/usage")
    public ResponseEntity<ProjectAiUsageResponse> getUsage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return ResponseEntity.ok(ProjectAiUsageResponse.from(
                projectAiUseCase.getUsage(projectId, UUID.fromString(jwt.getSubject()), from, to)
        ));
    }
}
