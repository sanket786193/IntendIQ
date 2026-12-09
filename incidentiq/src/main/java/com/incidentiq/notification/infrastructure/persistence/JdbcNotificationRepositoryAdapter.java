package com.incidentiq.notification.infrastructure.persistence;

import com.incidentiq.notification.application.port.out.NotificationRepositoryPort;
import com.incidentiq.notification.domain.model.DeliveryStatus;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class JdbcNotificationRepositoryAdapter implements NotificationRepositoryPort {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public JdbcNotificationRepositoryAdapter(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean insertNotificationIgnoreConflict(Notification n) {
        int rows = jdbc.update("""
                INSERT INTO notifications (
                    id, project_id, recipient_user_id, event_type, source_event_id,
                    resource_type, resource_id, incident_id, severity, title, summary,
                    action_url, payload, read_status, read_at, created_at
                ) VALUES (
                    :id, :projectId, :recipientUserId, :eventType, :sourceEventId,
                    :resourceType, :resourceId, :incidentId, :severity, :title, :summary,
                    :actionUrl, CAST(:payload AS jsonb), :readStatus, :readAt, :createdAt
                ) ON CONFLICT (project_id, recipient_user_id, source_event_id, event_type) DO NOTHING
                """,
                new MapSqlParameterSource()
                        .addValue("id", n.getId())
                        .addValue("projectId", n.getProjectId())
                        .addValue("recipientUserId", n.getRecipientUserId())
                        .addValue("eventType", n.getEventType())
                        .addValue("sourceEventId", n.getSourceEventId())
                        .addValue("resourceType", n.getResourceType())
                        .addValue("resourceId", n.getResourceId())
                        .addValue("incidentId", n.getIncidentId())
                        .addValue("severity", n.getSeverity().name())
                        .addValue("title", n.getTitle())
                        .addValue("summary", n.getSummary())
                        .addValue("actionUrl", n.getActionUrl())
                        .addValue("payload", toJson(n.getPayload()))
                        .addValue("readStatus", n.getReadStatus().name())
                        .addValue("readAt", ts(n.getReadAt()))
                        .addValue("createdAt", ts(n.getCreatedAt()))
        );
        return rows > 0;
    }

    @Override
    public List<Notification> findUserNotifications(
            UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter, int page, int size
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("limit", size)
                .addValue("offset", (long) page * size);
        StringBuilder sql = new StringBuilder("SELECT * FROM notifications WHERE recipient_user_id = :userId");
        appendNotificationFilters(sql, params, projectIdFilter, statusFilter);
        sql.append(" ORDER BY created_at DESC LIMIT :limit OFFSET :offset");
        return jdbc.query(sql.toString(), params, this::mapNotification);
    }

    @Override
    public long countUserNotifications(UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("userId", userId);
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM notifications WHERE recipient_user_id = :userId");
        appendNotificationFilters(sql, params, projectIdFilter, statusFilter);
        Long cnt = jdbc.queryForObject(sql.toString(), params, Long.class);
        return cnt != null ? cnt : 0L;
    }

    @Override
    public long countUnreadNotifications(UUID userId, UUID projectIdFilter) {
        return countUserNotifications(userId, projectIdFilter, NotificationReadStatus.UNREAD);
    }

    @Override
    public Optional<Notification> findNotificationByIdForUser(UUID notificationId, UUID userId) {
        List<Notification> rows = jdbc.query("""
                SELECT * FROM notifications WHERE id = :id AND recipient_user_id = :userId
                """,
                Map.of("id", notificationId, "userId", userId),
                this::mapNotification
        );
        return rows.stream().findFirst();
    }

    @Override
    public boolean markNotificationRead(UUID notificationId, UUID userId, Instant readAt) {
        int rows = jdbc.update("""
                UPDATE notifications
                SET read_status = 'READ', read_at = :readAt
                WHERE id = :id AND recipient_user_id = :userId AND read_status = 'UNREAD'
                """,
                Map.of("id", notificationId, "userId", userId, "readAt", ts(readAt))
        );
        return rows > 0;
    }

    @Override
    public int markAllNotificationsRead(UUID userId, UUID projectIdFilter, Instant readAt) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("readAt", ts(readAt));
        StringBuilder sql = new StringBuilder("""
                UPDATE notifications SET read_status = 'READ', read_at = :readAt
                WHERE recipient_user_id = :userId AND read_status = 'UNREAD'
                """);
        if (projectIdFilter != null) {
            sql.append(" AND project_id = :projectId");
            params.addValue("projectId", projectIdFilter);
        }
        return jdbc.update(sql.toString(), params);
    }

    @Override
    public Optional<NotificationPreference> findPreference(UUID userId, UUID projectId) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("userId", userId);
        String sql;
        if (projectId == null) {
            sql = "SELECT * FROM notification_preferences WHERE user_id = :userId AND project_id IS NULL";
        } else {
            sql = "SELECT * FROM notification_preferences WHERE user_id = :userId AND project_id = :projectId";
            params.addValue("projectId", projectId);
        }
        return jdbc.query(sql, params, this::mapPreference).stream().findFirst();
    }

    @Override
    public NotificationPreference upsertPreference(NotificationPreference p) {
        String channelsCsv = p.getEnabledChannels().stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        String eventsCsv = p.getSubscribedEventTypes().stream().sorted().collect(Collectors.joining(","));

        Optional<NotificationPreference> existing = findPreference(p.getUserId(), p.getProjectId());
        if (existing.isEmpty()) {
            jdbc.update("""
                    INSERT INTO notification_preferences (
                        id, user_id, project_id, enabled_channels, subscribed_event_types,
                        minimum_severity, quiet_hours_enabled, quiet_hours_start_hhmm,
                        quiet_hours_end_hhmm, timezone_id, critical_bypass_quiet_hours,
                        created_at, updated_at, version
                    ) VALUES (
                        :id, :userId, :projectId, :channels, :events, :minSev,
                        :qhEnabled, :qhStart, :qhEnd, :tz, :critBypass,
                        :createdAt, :updatedAt, :version
                    )
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", p.getId())
                            .addValue("userId", p.getUserId())
                            .addValue("projectId", p.getProjectId())
                            .addValue("channels", channelsCsv)
                            .addValue("events", eventsCsv)
                            .addValue("minSev", p.getMinimumSeverity().name())
                            .addValue("qhEnabled", p.isQuietHoursEnabled())
                            .addValue("qhStart", p.getQuietHoursStartHhmm())
                            .addValue("qhEnd", p.getQuietHoursEndHhmm())
                            .addValue("tz", p.getTimezoneId())
                            .addValue("critBypass", p.isCriticalBypassQuietHours())
                            .addValue("createdAt", ts(p.getCreatedAt()))
                            .addValue("updatedAt", ts(p.getUpdatedAt()))
                            .addValue("version", p.getVersion())
            );
            return p;
        }
        NotificationPreference current = existing.get();
        jdbc.update("""
                UPDATE notification_preferences
                SET enabled_channels = :channels,
                    subscribed_event_types = :events,
                    minimum_severity = :minSev,
                    quiet_hours_enabled = :qhEnabled,
                    quiet_hours_start_hhmm = :qhStart,
                    quiet_hours_end_hhmm = :qhEnd,
                    timezone_id = :tz,
                    critical_bypass_quiet_hours = :critBypass,
                    updated_at = :updatedAt,
                    version = version + 1
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", current.getId())
                        .addValue("channels", channelsCsv)
                        .addValue("events", eventsCsv)
                        .addValue("minSev", p.getMinimumSeverity().name())
                        .addValue("qhEnabled", p.isQuietHoursEnabled())
                        .addValue("qhStart", p.getQuietHoursStartHhmm())
                        .addValue("qhEnd", p.getQuietHoursEndHhmm())
                        .addValue("tz", p.getTimezoneId())
                        .addValue("critBypass", p.isCriticalBypassQuietHours())
                        .addValue("updatedAt", ts(p.getUpdatedAt()))
        );
        return findPreference(p.getUserId(), p.getProjectId()).orElse(p);
    }

    @Override
    public ProjectNotificationIntegration saveIntegration(ProjectNotificationIntegration i) {
        String eventsCsv = i.getSubscribedEventTypes().stream().sorted().collect(Collectors.joining(","));
        jdbc.update("""
                INSERT INTO project_notification_integrations (
                    id, project_id, channel_type, name, target_url, signing_secret_cipher,
                    subscribed_event_types, minimum_severity, enabled, created_by,
                    created_at, updated_at, version
                ) VALUES (
                    :id, :projectId, :channelType, :name, :targetUrl, :secretCipher,
                    :events, :minSev, :enabled, :createdBy, :createdAt, :updatedAt, :version
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", i.getId())
                        .addValue("projectId", i.getProjectId())
                        .addValue("channelType", i.getChannelType().name())
                        .addValue("name", i.getName())
                        .addValue("targetUrl", i.getTargetUrlCipher())
                        .addValue("secretCipher", i.getSigningSecretCipher())
                        .addValue("events", eventsCsv)
                        .addValue("minSev", i.getMinimumSeverity().name())
                        .addValue("enabled", i.isEnabled())
                        .addValue("createdBy", i.getCreatedBy())
                        .addValue("createdAt", ts(i.getCreatedAt()))
                        .addValue("updatedAt", ts(i.getUpdatedAt()))
                        .addValue("version", i.getVersion())
        );
        return i;
    }

    @Override
    public boolean updateIntegrationWithExpectedVersion(ProjectNotificationIntegration i, long expectedVersion) {
        String eventsCsv = i.getSubscribedEventTypes().stream().sorted().collect(Collectors.joining(","));
        int rows = jdbc.update("""
                UPDATE project_notification_integrations
                SET name = :name,
                    target_url = :targetUrl,
                    signing_secret_cipher = :secretCipher,
                    subscribed_event_types = :events,
                    minimum_severity = :minSev,
                    enabled = :enabled,
                    updated_at = :updatedAt,
                    version = version + 1
                WHERE id = :id AND project_id = :projectId AND version = :expectedVersion
                """,
                new MapSqlParameterSource()
                        .addValue("id", i.getId())
                        .addValue("projectId", i.getProjectId())
                        .addValue("name", i.getName())
                        .addValue("targetUrl", i.getTargetUrlCipher())
                        .addValue("secretCipher", i.getSigningSecretCipher())
                        .addValue("events", eventsCsv)
                        .addValue("minSev", i.getMinimumSeverity().name())
                        .addValue("enabled", i.isEnabled())
                        .addValue("updatedAt", ts(i.getUpdatedAt()))
                        .addValue("expectedVersion", expectedVersion)
        );
        if (rows > 0) {
            i.incrementVersion();
            return true;
        }
        return false;
    }

    @Override
    public Optional<ProjectNotificationIntegration> findIntegrationById(UUID projectId, UUID integrationId) {
        return jdbc.query("""
                SELECT * FROM project_notification_integrations WHERE id = :id AND project_id = :projectId
                """,
                Map.of("id", integrationId, "projectId", projectId),
                this::mapIntegration
        ).stream().findFirst();
    }

    @Override
    public List<ProjectNotificationIntegration> findIntegrationsByProject(UUID projectId) {
        return jdbc.query("""
                SELECT * FROM project_notification_integrations
                WHERE project_id = :projectId
                ORDER BY created_at DESC
                """,
                Map.of("projectId", projectId),
                this::mapIntegration
        );
    }

    @Override
    public boolean deleteIntegration(UUID projectId, UUID integrationId) {
        return jdbc.update(
                "DELETE FROM project_notification_integrations WHERE id = :id AND project_id = :projectId",
                Map.of("id", integrationId, "projectId", projectId)
        ) > 0;
    }

    @Override
    public boolean insertDeliveryIgnoreConflict(NotificationDelivery d) {
        int rows = jdbc.update("""
                INSERT INTO notification_deliveries (
                    id, idempotency_key, project_id, notification_id, recipient_user_id, integration_id,
                    event_type, source_event_id, channel_type, destination_masked, subject, body_text,
                    body_html, payload_json, status, attempt_count, max_attempts, next_attempt_at,
                    claimed_by, claim_token, claimed_until, last_error_code, last_error_summary,
                    sent_at, created_at, updated_at, version
                ) VALUES (
                    :id, :idempotencyKey, :projectId, :notificationId, :recipientUserId, :integrationId,
                    :eventType, :sourceEventId, :channelType, :destMasked, :subject, :bodyText,
                    :bodyHtml, :payloadJson, :status, :attemptCount, :maxAttempts, :nextAttemptAt,
                    :claimedBy, :claimToken, :claimedUntil, :errCode, :errSummary,
                    :sentAt, :createdAt, :updatedAt, :version
                ) ON CONFLICT (idempotency_key) DO NOTHING
                """,
                new MapSqlParameterSource()
                        .addValue("id", d.getId())
                        .addValue("idempotencyKey", d.getIdempotencyKey())
                        .addValue("projectId", d.getProjectId())
                        .addValue("notificationId", d.getNotificationId())
                        .addValue("recipientUserId", d.getRecipientUserId())
                        .addValue("integrationId", d.getIntegrationId())
                        .addValue("eventType", d.getEventType())
                        .addValue("sourceEventId", d.getSourceEventId())
                        .addValue("channelType", d.getChannelType().name())
                        .addValue("destMasked", d.getDestinationMasked())
                        .addValue("subject", d.getSubject())
                        .addValue("bodyText", d.getBodyText())
                        .addValue("bodyHtml", d.getBodyHtml())
                        .addValue("payloadJson", d.getPayloadJson())
                        .addValue("status", d.getStatus().name())
                        .addValue("attemptCount", d.getAttemptCount())
                        .addValue("maxAttempts", d.getMaxAttempts())
                        .addValue("nextAttemptAt", ts(d.getNextAttemptAt()))
                        .addValue("claimedBy", d.getClaimedBy())
                        .addValue("claimToken", d.getClaimToken())
                        .addValue("claimedUntil", ts(d.getClaimedUntil()))
                        .addValue("errCode", d.getLastErrorCode())
                        .addValue("errSummary", d.getLastErrorSummary())
                        .addValue("sentAt", ts(d.getSentAt()))
                        .addValue("createdAt", ts(d.getCreatedAt()))
                        .addValue("updatedAt", ts(d.getUpdatedAt()))
                        .addValue("version", d.getVersion())
        );
        return rows > 0;
    }

    @Override
    public Optional<NotificationDelivery> findDeliveryById(UUID projectId, UUID deliveryId) {
        return jdbc.query(
                "SELECT * FROM notification_deliveries WHERE id = :id AND project_id = :projectId",
                Map.of("id", deliveryId, "projectId", projectId),
                this::mapDelivery
        ).stream().findFirst();
    }

    @Override
    public List<NotificationDelivery> findDeliveriesByProject(UUID projectId, int page, int size) {
        return jdbc.query("""
                SELECT * FROM notification_deliveries
                WHERE project_id = :projectId
                ORDER BY created_at DESC
                LIMIT :limit OFFSET :offset
                """,
                Map.of("projectId", projectId, "limit", size, "offset", (long) page * size),
                this::mapDelivery
        );
    }

    @Override
    public long countDeliveriesByProject(UUID projectId) {
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification_deliveries WHERE project_id = :projectId",
                Map.of("projectId", projectId),
                Long.class
        );
        return cnt != null ? cnt : 0L;
    }

    @Override
    public List<NotificationDelivery> claimPendingBatch(String workerId, UUID token, Instant now, Instant leaseUntil, int limit) {
        return jdbc.query("""
                WITH candidates AS (
                    SELECT id FROM notification_deliveries
                    WHERE status IN ('PENDING', 'RETRY_SCHEDULED')
                      AND next_attempt_at <= :now
                    ORDER BY next_attempt_at ASC, created_at ASC
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE notification_deliveries d
                SET status = 'PROCESSING',
                    claimed_by = :workerId,
                    claim_token = :token,
                    claimed_until = :leaseUntil,
                    updated_at = :now,
                    version = d.version + 1
                FROM candidates
                WHERE d.id = candidates.id
                RETURNING d.*
                """,
                Map.of("workerId", workerId, "token", token, "now", ts(now), "leaseUntil", ts(leaseUntil), "limit", limit),
                this::mapDelivery
        );
    }

    @Override
    public Optional<NotificationDelivery> claimSpecificDelivery(UUID deliveryId, String workerId, UUID token, Instant now, Instant leaseUntil) {
        return jdbc.query("""
                UPDATE notification_deliveries
                SET status = 'PROCESSING',
                    claimed_by = :workerId,
                    claim_token = :token,
                    claimed_until = :leaseUntil,
                    updated_at = :now,
                    version = version + 1
                WHERE id = :id AND status IN ('PENDING', 'RETRY_SCHEDULED')
                RETURNING *
                """,
                Map.of("id", deliveryId, "workerId", workerId, "token", token, "now", ts(now), "leaseUntil", ts(leaseUntil)),
                this::mapDelivery
        ).stream().findFirst();
    }

    @Override
    public int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int limit) {
        return jdbc.update("""
                WITH stale AS (
                    SELECT id FROM notification_deliveries
                    WHERE status = 'PROCESSING' AND claimed_until < :now
                    ORDER BY claimed_until ASC
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE notification_deliveries d
                SET status = CASE WHEN d.attempt_count + 1 >= d.max_attempts THEN 'DEAD_LETTER' ELSE 'RETRY_SCHEDULED' END,
                    claimed_by = NULL,
                    claim_token = NULL,
                    claimed_until = NULL,
                    next_attempt_at = :nextAttemptAt,
                    last_error_code = 'WORKER_LEASE_EXPIRED',
                    last_error_summary = 'Recovered after delivery worker lease expired',
                    updated_at = :now,
                    version = d.version + 1
                FROM stale
                WHERE d.id = stale.id
                """,
                Map.of("now", ts(now), "nextAttemptAt", ts(nextAttemptAt), "limit", limit)
        );
    }

    @Override
    public boolean updateDeliveryWithLeaseCheck(NotificationDelivery d, UUID expectedToken, long expectedVersion) {
        int rows = jdbc.update("""
                UPDATE notification_deliveries
                SET status = :status,
                    attempt_count = :attemptCount,
                    next_attempt_at = :nextAttemptAt,
                    claimed_by = :claimedBy,
                    claim_token = :claimToken,
                    claimed_until = :claimedUntil,
                    last_error_code = :errCode,
                    last_error_summary = :errSummary,
                    sent_at = :sentAt,
                    updated_at = :updatedAt,
                    version = version + 1
                WHERE id = :id AND claim_token = :expectedToken AND version = :expectedVersion
                """,
                new MapSqlParameterSource()
                        .addValue("id", d.getId())
                        .addValue("expectedToken", expectedToken)
                        .addValue("expectedVersion", expectedVersion)
                        .addValue("status", d.getStatus().name())
                        .addValue("attemptCount", d.getAttemptCount())
                        .addValue("nextAttemptAt", ts(d.getNextAttemptAt()))
                        .addValue("claimedBy", d.getClaimedBy())
                        .addValue("claimToken", d.getClaimToken())
                        .addValue("claimedUntil", ts(d.getClaimedUntil()))
                        .addValue("errCode", d.getLastErrorCode())
                        .addValue("errSummary", d.getLastErrorSummary())
                        .addValue("sentAt", ts(d.getSentAt()))
                        .addValue("updatedAt", ts(d.getUpdatedAt()))
        );
        if (rows > 0) {
            d.incrementVersion();
            return true;
        }
        return false;
    }

    @Override
    public boolean updateDeliveryWithExpectedVersion(NotificationDelivery d, long expectedVersion) {
        int rows = jdbc.update("""
                UPDATE notification_deliveries
                SET status = :status,
                    next_attempt_at = :nextAttemptAt,
                    claimed_by = NULL,
                    claim_token = NULL,
                    claimed_until = NULL,
                    updated_at = :updatedAt,
                    version = version + 1
                WHERE id = :id AND version = :expectedVersion
                """,
                new MapSqlParameterSource()
                        .addValue("id", d.getId())
                        .addValue("expectedVersion", expectedVersion)
                        .addValue("status", d.getStatus().name())
                        .addValue("nextAttemptAt", ts(d.getNextAttemptAt()))
                        .addValue("updatedAt", ts(d.getUpdatedAt()))
        );
        if (rows > 0) {
            d.incrementVersion();
            return true;
        }
        return false;
    }

    @Override
    public void insertDeliveryAttempt(NotificationDeliveryAttempt a) {
        jdbc.update("""
                INSERT INTO notification_delivery_attempts (
                    id, delivery_id, attempt_number, worker_id, outcome,
                    error_code, sanitized_error, duration_ms, created_at
                ) VALUES (
                    :id, :deliveryId, :attemptNumber, :workerId, :outcome,
                    :errorCode, :sanitizedError, :durationMs, :createdAt
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", a.id())
                        .addValue("deliveryId", a.deliveryId())
                        .addValue("attemptNumber", a.attemptNumber())
                        .addValue("workerId", a.workerId())
                        .addValue("outcome", a.outcome())
                        .addValue("errorCode", a.errorCode())
                        .addValue("sanitizedError", a.sanitizedError())
                        .addValue("durationMs", a.durationMs())
                        .addValue("createdAt", ts(a.createdAt()))
        );
    }

    @Override
    public List<NotificationDeliveryAttempt> findAttemptsByDeliveryId(UUID deliveryId) {
        return jdbc.query("""
                SELECT * FROM notification_delivery_attempts
                WHERE delivery_id = :deliveryId
                ORDER BY attempt_number DESC
                """,
                Map.of("deliveryId", deliveryId),
                (rs, rowNum) -> new NotificationDeliveryAttempt(
                        rs.getObject("id", UUID.class),
                        rs.getObject("delivery_id", UUID.class),
                        rs.getInt("attempt_number"),
                        rs.getString("worker_id"),
                        rs.getString("outcome"),
                        rs.getString("error_code"),
                        rs.getString("sanitized_error"),
                        rs.getLong("duration_ms"),
                        inst(rs, "created_at")
                )
        );
    }

    private void appendNotificationFilters(
            StringBuilder sql,
            MapSqlParameterSource params,
            UUID projectIdFilter,
            NotificationReadStatus statusFilter
    ) {
        if (projectIdFilter != null) {
            sql.append(" AND project_id = :projectId");
            params.addValue("projectId", projectIdFilter);
        }
        if (statusFilter != null) {
            sql.append(" AND read_status = :readStatus");
            params.addValue("readStatus", statusFilter.name());
        }
    }

    private Notification mapNotification(ResultSet rs, int rowNum) throws SQLException {
        return new Notification(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("recipient_user_id", UUID.class),
                rs.getString("event_type"),
                rs.getObject("source_event_id", UUID.class),
                rs.getString("resource_type"),
                rs.getObject("resource_id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                NotificationSeverity.fromString(rs.getString("severity")),
                rs.getString("title"),
                rs.getString("summary"),
                rs.getString("action_url"),
                fromJson(rs.getString("payload")),
                NotificationReadStatus.valueOf(rs.getString("read_status")),
                inst(rs, "read_at"),
                inst(rs, "created_at")
        );
    }

    private NotificationPreference mapPreference(ResultSet rs, int rowNum) throws SQLException {
        Set<NotificationChannel> channels = parseChannels(rs.getString("enabled_channels"));
        Set<String> events = parseStringSet(rs.getString("subscribed_event_types"));
        return new NotificationPreference(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getObject("project_id", UUID.class),
                channels,
                events,
                NotificationSeverity.fromString(rs.getString("minimum_severity")),
                rs.getBoolean("quiet_hours_enabled"),
                rs.getString("quiet_hours_start_hhmm"),
                rs.getString("quiet_hours_end_hhmm"),
                rs.getString("timezone_id"),
                rs.getBoolean("critical_bypass_quiet_hours"),
                inst(rs, "created_at"),
                inst(rs, "updated_at"),
                rs.getLong("version")
        );
    }

    private ProjectNotificationIntegration mapIntegration(ResultSet rs, int rowNum) throws SQLException {
        return new ProjectNotificationIntegration(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                NotificationChannel.fromString(rs.getString("channel_type")),
                rs.getString("name"),
                rs.getString("target_url"),
                rs.getString("signing_secret_cipher"),
                parseStringSet(rs.getString("subscribed_event_types")),
                NotificationSeverity.fromString(rs.getString("minimum_severity")),
                rs.getBoolean("enabled"),
                rs.getObject("created_by", UUID.class),
                inst(rs, "created_at"),
                inst(rs, "updated_at"),
                rs.getLong("version")
        );
    }

    private NotificationDelivery mapDelivery(ResultSet rs, int rowNum) throws SQLException {
        return new NotificationDelivery(
                rs.getObject("id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getObject("project_id", UUID.class),
                rs.getObject("notification_id", UUID.class),
                rs.getObject("recipient_user_id", UUID.class),
                rs.getObject("integration_id", UUID.class),
                rs.getString("event_type"),
                rs.getObject("source_event_id", UUID.class),
                NotificationChannel.fromString(rs.getString("channel_type")),
                rs.getString("destination_masked"),
                rs.getString("subject"),
                rs.getString("body_text"),
                rs.getString("body_html"),
                rs.getString("payload_json"),
                DeliveryStatus.valueOf(rs.getString("status")),
                rs.getInt("attempt_count"),
                rs.getInt("max_attempts"),
                inst(rs, "next_attempt_at"),
                rs.getString("claimed_by"),
                rs.getObject("claim_token", UUID.class),
                inst(rs, "claimed_until"),
                rs.getString("last_error_code"),
                rs.getString("last_error_summary"),
                inst(rs, "sent_at"),
                inst(rs, "created_at"),
                inst(rs, "updated_at"),
                rs.getLong("version")
        );
    }

    private Set<NotificationChannel> parseChannels(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(NotificationChannel::fromString)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> parseStringSet(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload != null ? payload : Collections.emptyMap());
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Map<String, Object> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private Timestamp ts(Instant instant) {
        return instant != null ? Timestamp.from(instant) : null;
    }

    private Instant inst(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t != null ? t.toInstant() : null;
    }
}
