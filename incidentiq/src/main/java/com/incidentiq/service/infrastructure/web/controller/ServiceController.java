package com.incidentiq.service.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.service.application.command.RegisterServiceCommand;
import com.incidentiq.service.application.command.UpdateServiceCommand;
import com.incidentiq.service.application.port.in.ArchiveServiceUseCase;
import com.incidentiq.service.application.port.in.DisableServiceUseCase;
import com.incidentiq.service.application.port.in.EnableServiceUseCase;
import com.incidentiq.service.application.port.in.GetServiceUseCase;
import com.incidentiq.service.application.port.in.ListServicesUseCase;
import com.incidentiq.service.application.port.in.RegisterServiceUseCase;
import com.incidentiq.service.application.port.in.UpdateServiceUseCase;
import com.incidentiq.service.application.query.ListServicesQuery;
import com.incidentiq.service.application.result.ServiceResult;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceStatus;
import com.incidentiq.service.infrastructure.web.dto.request.RegisterServiceRequest;
import com.incidentiq.service.infrastructure.web.dto.request.UpdateServiceRequest;
import com.incidentiq.service.infrastructure.web.dto.response.ServiceResponse;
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
@RequestMapping("/api/v1/projects/{projectId}/services")
public class ServiceController {

    private final RegisterServiceUseCase registerServiceUseCase;
    private final GetServiceUseCase getServiceUseCase;
    private final ListServicesUseCase listServicesUseCase;
    private final UpdateServiceUseCase updateServiceUseCase;
    private final EnableServiceUseCase enableServiceUseCase;
    private final DisableServiceUseCase disableServiceUseCase;
    private final ArchiveServiceUseCase archiveServiceUseCase;

    public ServiceController(
            RegisterServiceUseCase registerServiceUseCase,
            GetServiceUseCase getServiceUseCase,
            ListServicesUseCase listServicesUseCase,
            UpdateServiceUseCase updateServiceUseCase,
            EnableServiceUseCase enableServiceUseCase,
            DisableServiceUseCase disableServiceUseCase,
            ArchiveServiceUseCase archiveServiceUseCase
    ) {
        this.registerServiceUseCase = registerServiceUseCase;
        this.getServiceUseCase = getServiceUseCase;
        this.listServicesUseCase = listServicesUseCase;
        this.updateServiceUseCase = updateServiceUseCase;
        this.enableServiceUseCase = enableServiceUseCase;
        this.disableServiceUseCase = disableServiceUseCase;
        this.archiveServiceUseCase = archiveServiceUseCase;
    }

    @PostMapping
    public ResponseEntity<ServiceResponse> registerService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody RegisterServiceRequest request
    ) {
        ServiceResult result = registerServiceUseCase.register(new RegisterServiceCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.name(),
                request.description(),
                request.environment(),
                request.technologyStack(),
                request.serviceVersion()
        ));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{serviceId}")
                .buildAndExpand(result.id())
                .toUri();
        return ResponseEntity.created(location).body(ServiceResponse.from(result));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ServiceResponse>> listServices(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) ServiceEnvironment environment,
            @RequestParam(required = false) ServiceStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        PagedResponse<ServiceResult> result = listServicesUseCase.listServices(new ListServicesQuery(
                projectId,
                UUID.fromString(jwt.getSubject()),
                environment,
                status,
                search,
                page,
                size,
                sortBy,
                sortDirection
        ));
        PagedResponse<ServiceResponse> response = new PagedResponse<>(
                result.content().stream().map(ServiceResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages(),
                result.first(),
                result.last()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{serviceId}")
    public ResponseEntity<ServiceResponse> getService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId
    ) {
        ServiceResult result = getServiceUseCase.getService(projectId, serviceId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ServiceResponse.from(result));
    }

    @PatchMapping("/{serviceId}")
    public ResponseEntity<ServiceResponse> updateService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody UpdateServiceRequest request
    ) {
        ServiceResult result = updateServiceUseCase.update(new UpdateServiceCommand(
                projectId,
                serviceId,
                UUID.fromString(jwt.getSubject()),
                request.name(),
                request.description(),
                request.technologyStack(),
                request.serviceVersion()
        ));
        return ResponseEntity.ok(ServiceResponse.from(result));
    }

    @PostMapping("/{serviceId}/disable")
    public ResponseEntity<ServiceResponse> disableService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId
    ) {
        ServiceResult result = disableServiceUseCase.disable(projectId, serviceId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ServiceResponse.from(result));
    }

    @PostMapping("/{serviceId}/enable")
    public ResponseEntity<ServiceResponse> enableService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId
    ) {
        ServiceResult result = enableServiceUseCase.enable(projectId, serviceId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ServiceResponse.from(result));
    }

    @PostMapping("/{serviceId}/archive")
    public ResponseEntity<ServiceResponse> archiveService(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId
    ) {
        ServiceResult result = archiveServiceUseCase.archive(projectId, serviceId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(ServiceResponse.from(result));
    }
}
