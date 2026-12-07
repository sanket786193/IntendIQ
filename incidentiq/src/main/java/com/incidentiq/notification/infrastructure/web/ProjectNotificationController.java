package com.incidentiq.notification.infrastructure.web;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase.CreateIntegrationCommand;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase.UpdateIntegrationCommand;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase.UpdatePreferenceCommand;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.CreateIntegrationRequest;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.DeliveryDetailsResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.DeliveryResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.IntegrationResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.PreferenceResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.UpdateIntegrationRequest;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.UpdatePreferenceRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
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

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public class ProjectNotificationController {

    private final ManageNotificationsUseCase notificationsUseCase;
    private final SecretCipherPort secretCipher;

    public ProjectNotificationController(ManageNotificationsUseCase notificationsUseCase, SecretCipherPort secretCipher) {
        this.notificationsUseCase = notificationsUseCase;
        this.secretCipher = secretCipher;
    }

    @GetMapping("/notification-preferences")
    public ResponseEntity<PreferenceResponse> getProjectPreference(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(PreferenceResponse.from(notificationsUseCase.getPreference(userId, projectId)));
    }

    @PutMapping("/notification-preferences")
    public ResponseEntity<PreferenceResponse> updateProjectPreference(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdatePreferenceRequest req
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Set<NotificationChannel> channels = req.enabledChannels().stream()
                .map(NotificationChannel::fromString)
                .collect(Collectors.toSet());
        return ResponseEntity.ok(PreferenceResponse.from(notificationsUseCase.updatePreference(new UpdatePreferenceCommand(
                userId, projectId, channels, req.subscribedEventTypes(),
                NotificationSeverity.fromString(req.minimumSeverity()),
                req.quietHoursEnabled(), req.quietHoursStart(), req.quietHoursEnd(),
                req.timezoneId(), req.criticalBypassQuietHours()
        ))));
    }

    @GetMapping("/notifications/integrations")
    public ResponseEntity<List<IntegrationResponse>> listIntegrations(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        List<IntegrationResponse> items = notificationsUseCase.listIntegrations(projectId, userId).stream()
                .map(i -> IntegrationResponse.from(i, secretCipher.decrypt(i.getTargetUrlCipher())))
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping("/notifications/integrations")
    public ResponseEntity<IntegrationResponse> createIntegration(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateIntegrationRequest req
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        ProjectNotificationIntegration created = notificationsUseCase.createIntegration(new CreateIntegrationCommand(
                projectId,
                userId,
                NotificationChannel.fromString(req.channelType()),
                req.name(),
                req.targetUrl(),
                req.signingSecret(),
                req.subscribedEventTypes(),
                NotificationDtos.parseSeverityOrDefault(req.minimumSeverity(), NotificationSeverity.MEDIUM),
                req.enabled() == null || req.enabled()
        ));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(IntegrationResponse.from(created, secretCipher.decrypt(created.getTargetUrlCipher())));
    }

    @PatchMapping("/notifications/integrations/{integrationId}")
    public ResponseEntity<IntegrationResponse> updateIntegration(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID integrationId,
            @Valid @RequestBody UpdateIntegrationRequest req
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        ProjectNotificationIntegration updated = notificationsUseCase.updateIntegration(new UpdateIntegrationCommand(
                projectId,
                integrationId,
                userId,
                req.name(),
                req.targetUrl(),
                req.signingSecret(),
                req.subscribedEventTypes(),
                req.minimumSeverity() != null ? NotificationSeverity.fromString(req.minimumSeverity()) : null,
                req.enabled() != null ? req.enabled() : true,
                req.expectedVersion()
        ));
        return ResponseEntity.ok(IntegrationResponse.from(updated, secretCipher.decrypt(updated.getTargetUrlCipher())));
    }

    @DeleteMapping("/notifications/integrations/{integrationId}")
    public ResponseEntity<Void> deleteIntegration(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID integrationId
    ) {
        notificationsUseCase.deleteIntegration(projectId, integrationId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notifications/deliveries")
    public ResponseEntity<PagedResponse<DeliveryResponse>> listDeliveries(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PagedResponse<NotificationDelivery> res = notificationsUseCase.listDeliveries(
                projectId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(DeliveryResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @GetMapping("/notifications/deliveries/{deliveryId}")
    public ResponseEntity<DeliveryDetailsResponse> getDeliveryDetails(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID deliveryId
    ) {
        return ResponseEntity.ok(DeliveryDetailsResponse.from(
                notificationsUseCase.getDeliveryDetails(projectId, deliveryId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/notifications/deliveries/{deliveryId}/retry")
    public ResponseEntity<DeliveryResponse> retryDelivery(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID deliveryId
    ) {
        return ResponseEntity.accepted().body(DeliveryResponse.from(
                notificationsUseCase.retryDelivery(projectId, deliveryId, UUID.fromString(jwt.getSubject()))
        ));
    }
}
