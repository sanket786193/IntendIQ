package com.incidentiq.service.infrastructure.web.controller;

import com.incidentiq.service.application.command.GenerateServiceCredentialCommand;
import com.incidentiq.service.application.command.RevokeServiceCredentialCommand;
import com.incidentiq.service.application.command.RotateServiceCredentialCommand;
import com.incidentiq.service.application.port.in.GenerateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.ListServiceCredentialsUseCase;
import com.incidentiq.service.application.port.in.RevokeServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.RotateServiceCredentialUseCase;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;
import com.incidentiq.service.infrastructure.web.dto.request.CreateServiceCredentialRequest;
import com.incidentiq.service.infrastructure.web.dto.request.RotateServiceCredentialRequest;
import com.incidentiq.service.infrastructure.web.dto.response.GeneratedServiceCredentialResponse;
import com.incidentiq.service.infrastructure.web.dto.response.ServiceCredentialSummaryResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/services/{serviceId}/credentials")
public class ServiceCredentialController {

    private final GenerateServiceCredentialUseCase generateUseCase;
    private final ListServiceCredentialsUseCase listUseCase;
    private final RotateServiceCredentialUseCase rotateUseCase;
    private final RevokeServiceCredentialUseCase revokeUseCase;

    public ServiceCredentialController(
            GenerateServiceCredentialUseCase generateUseCase,
            ListServiceCredentialsUseCase listUseCase,
            RotateServiceCredentialUseCase rotateUseCase,
            RevokeServiceCredentialUseCase revokeUseCase
    ) {
        this.generateUseCase = generateUseCase;
        this.listUseCase = listUseCase;
        this.rotateUseCase = rotateUseCase;
        this.revokeUseCase = revokeUseCase;
    }

    @PostMapping
    public ResponseEntity<GeneratedServiceCredentialResponse> generateCredential(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody(required = false) CreateServiceCredentialRequest request
    ) {
        GeneratedServiceCredentialResult result = generateUseCase.generate(new GenerateServiceCredentialCommand(
                projectId,
                serviceId,
                UUID.fromString(jwt.getSubject()),
                request != null ? request.name() : null,
                request != null ? request.expiresInDays() : null
        ));
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(GeneratedServiceCredentialResponse.from(result));
    }

    @GetMapping
    public ResponseEntity<List<ServiceCredentialSummaryResponse>> listCredentials(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId
    ) {
        List<ServiceCredentialSummaryResponse> list = listUseCase
                .listCredentials(projectId, serviceId, UUID.fromString(jwt.getSubject()))
                .stream()
                .map(ServiceCredentialSummaryResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/{credentialId}/rotate")
    public ResponseEntity<GeneratedServiceCredentialResponse> rotateCredential(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId,
            @PathVariable UUID credentialId,
            @Valid @RequestBody(required = false) RotateServiceCredentialRequest request
    ) {
        GeneratedServiceCredentialResult result = rotateUseCase.rotate(new RotateServiceCredentialCommand(
                projectId,
                serviceId,
                credentialId,
                UUID.fromString(jwt.getSubject()),
                request != null ? request.expiresInDays() : null
        ));
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(GeneratedServiceCredentialResponse.from(result));
    }

    @PostMapping("/{credentialId}/revoke")
    public ResponseEntity<Void> revokeCredential(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID serviceId,
            @PathVariable UUID credentialId
    ) {
        revokeUseCase.revoke(new RevokeServiceCredentialCommand(
                projectId,
                serviceId,
                credentialId,
                UUID.fromString(jwt.getSubject())
        ));
        return ResponseEntity.noContent()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }
}
