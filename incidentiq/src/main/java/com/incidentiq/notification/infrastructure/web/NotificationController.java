package com.incidentiq.notification.infrastructure.web;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase.UpdatePreferenceCommand;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.NotificationResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.PreferenceResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.UnreadCountResponse;
import com.incidentiq.notification.infrastructure.web.dto.NotificationDtos.UpdatePreferenceRequest;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

    private final ManageNotificationsUseCase notificationsUseCase;

    public NotificationController(ManageNotificationsUseCase notificationsUseCase) {
        this.notificationsUseCase = notificationsUseCase;
    }

    @GetMapping("/api/v1/notifications")
    public ResponseEntity<PagedResponse<NotificationResponse>> listMyNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        NotificationReadStatus readStatus = (status != null && !status.isBlank())
                ? NotificationReadStatus.valueOf(status.trim().toUpperCase())
                : null;
        PagedResponse<Notification> res = notificationsUseCase.listUserNotifications(userId, projectId, readStatus, page, size);
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(NotificationResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @GetMapping("/api/v1/notifications/unread-count")
    public ResponseEntity<UnreadCountResponse> unreadCount(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID projectId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(new UnreadCountResponse(notificationsUseCase.countUnreadNotifications(userId, projectId)));
    }

    @PostMapping("/api/v1/notifications/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID notificationId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(NotificationResponse.from(notificationsUseCase.markNotificationRead(notificationId, userId)));
    }

    @PostMapping("/api/v1/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllRead(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID projectId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        int updated = notificationsUseCase.markAllNotificationsRead(userId, projectId);
        return ResponseEntity.ok(Map.of("markedReadCount", updated));
    }

    @GetMapping("/api/v1/users/me/notification-preferences")
    public ResponseEntity<PreferenceResponse> getGlobalPreferences(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(PreferenceResponse.from(notificationsUseCase.getPreference(userId, null)));
    }

    @PutMapping("/api/v1/users/me/notification-preferences")
    public ResponseEntity<PreferenceResponse> updateGlobalPreferences(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdatePreferenceRequest req
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Set<NotificationChannel> channels = req.enabledChannels().stream()
                .map(NotificationChannel::fromString)
                .collect(Collectors.toSet());
        return ResponseEntity.ok(PreferenceResponse.from(notificationsUseCase.updatePreference(new UpdatePreferenceCommand(
                userId, null, channels, req.subscribedEventTypes(),
                NotificationSeverity.fromString(req.minimumSeverity()),
                req.quietHoursEnabled(), req.quietHoursStart(), req.quietHoursEnd(),
                req.timezoneId(), req.criticalBypassQuietHours()
        ))));
    }
}
