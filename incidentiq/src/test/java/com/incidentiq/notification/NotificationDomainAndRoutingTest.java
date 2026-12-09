package com.incidentiq.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.notification.application.port.out.NotificationChannelSenderPort;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.application.port.out.NotificationEventPublisherPort;
import com.incidentiq.notification.application.port.out.NotificationMetricsPort;
import com.incidentiq.notification.application.port.out.NotificationRepositoryPort;
import com.incidentiq.notification.application.port.out.RealtimeStreamPort;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.application.template.NotificationTemplateService;
import com.incidentiq.notification.application.template.NotificationTemplateService.RenderedTemplates;
import com.incidentiq.notification.application.usecase.NotificationDeliveryExecutionService;
import com.incidentiq.notification.application.usecase.NotificationRoutingService;
import com.incidentiq.notification.domain.exception.NotificationDeliveryException;
import com.incidentiq.notification.domain.exception.NotificationValidationException;
import com.incidentiq.notification.domain.model.DeliveryStatus;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.NotificationTriggerEvent;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.HmacSignatureSigner;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import com.incidentiq.notification.domain.service.QuietHoursEvaluator;
import com.incidentiq.notification.domain.service.WebhookUrlValidator;
import com.incidentiq.notification.infrastructure.channel.EmailNotificationChannelAdapter;
import com.incidentiq.notification.infrastructure.config.NotificationProperties;
import com.incidentiq.notification.infrastructure.security.AesSecretCipherAdapter;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.PipedReader;
import java.io.PipedWriter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class NotificationDomainAndRoutingTest {

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_ACTIVE = UUID.randomUUID();
    private static final UUID USER_DISABLED = UUID.randomUUID();

    @Test
    void quietHoursHandlesSameDayAndMidnightCrossingWithCriticalBypass() {
        Instant at2330Utc = Instant.parse("2026-12-07T23:30:00Z");
        Instant at0630Utc = Instant.parse("2026-12-08T06:30:00Z");
        Instant at1200Utc = Instant.parse("2026-12-08T12:00:00Z");

        NotificationPreference pref = new NotificationPreference(
                UUID.randomUUID(), USER_ACTIVE, PROJECT_ID,
                EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL),
                NotificationPreference.DEFAULT_EVENT_TYPES,
                NotificationSeverity.LOW,
                true, "22:00", "07:00", "UTC", true,
                at1200Utc, at1200Utc, 0L
        );

        assertThat(pref.isSuppressedByQuietHours(NotificationChannel.EMAIL, NotificationSeverity.HIGH, at2330Utc)).isTrue();
        assertThat(pref.isSuppressedByQuietHours(NotificationChannel.EMAIL, NotificationSeverity.HIGH, at0630Utc)).isTrue();
        assertThat(pref.isSuppressedByQuietHours(NotificationChannel.EMAIL, NotificationSeverity.HIGH, at1200Utc)).isFalse();
        assertThat(pref.isSuppressedByQuietHours(NotificationChannel.EMAIL, NotificationSeverity.CRITICAL, at2330Utc)).isFalse();
        assertThat(pref.isSuppressedByQuietHours(NotificationChannel.IN_APP, NotificationSeverity.MEDIUM, at2330Utc)).isFalse();

        assertThatThrownBy(() -> QuietHoursEvaluator.validateConfiguration(true, "99:99", "07:00", "UTC"))
                .isInstanceOf(NotificationValidationException.class);
        assertThatThrownBy(() -> QuietHoursEvaluator.validateConfiguration(true, "22:00", "07:00", "Invalid/Zone"))
                .isInstanceOf(NotificationValidationException.class);
    }

    @Test
    void ssrfValidatorHmacSigningAndHtmlCrlfSanitizationEnforced() {
        assertThatThrownBy(() -> WebhookUrlValidator.validateAndParse("http://localhost:8080/hook", false, false))
                .isInstanceOf(NotificationValidationException.class);
        assertThatThrownBy(() -> WebhookUrlValidator.validateAndParse("https://169.254.169.254/latest/meta-data", false, false))
                .isInstanceOf(NotificationValidationException.class);
        assertThatThrownBy(() -> WebhookUrlValidator.validateAndParse("https://10.0.0.5/internal", false, false))
                .isInstanceOf(NotificationValidationException.class);
        assertThatThrownBy(() -> WebhookUrlValidator.validateAndParse("https://user:pass@hooks.example.com/abc", false, false))
                .isInstanceOf(NotificationValidationException.class);

        String sig = HmacSignatureSigner.sign("whsec_supersecret", 1733550000L, "{\"hello\":\"world\"}");
        assertThat(sig).startsWith("sha256=").hasSize(71);

        NotificationTemplateService templates = new NotificationTemplateService();
        RenderedTemplates rendered = templates.render(
                new NotificationTriggerEvent(
                        UUID.randomUUID(), "INCIDENT_CREATED", PROJECT_ID, UUID.randomUUID(), "PRODUCTION",
                        "INCIDENT", UUID.randomUUID(), UUID.randomUUID(), "INC-42",
                        NotificationSeverity.CRITICAL, null, null,
                        "<script>alert(1)</script>\r\nBcc: evil@attacker.com",
                        "DB leaked sk-proj-secret1234567890abcd & <b>xss</b>",
                        "/projects/" + PROJECT_ID + "/incidents/123", "corr-1", Instant.now(), Map.of()
                ),
                "https://app.incidentiq.dev",
                "Checkout Platform"
        );
        assertThat(rendered.subject()).doesNotContain("\r").doesNotContain("\n");
        assertThat(rendered.html()).doesNotContain("<script>").contains("&lt;script&gt;").doesNotContain("sk-proj-secret");

        AesSecretCipherAdapter cipher = new AesSecretCipherAdapter("unit-test-hmac-secret");
        String encrypted = cipher.encrypt("https://hooks.slack.com/services/T000/B000/XXXX");
        assertThat(encrypted).startsWith("enc:v1:");
        assertThat(cipher.decrypt(encrypted)).isEqualTo("https://hooks.slack.com/services/T000/B000/XXXX");
    }

    @Test
    void routingDeduplicationQuietHoursRetryAndSseBroadcast() {
        Instant quietInstant = Instant.parse("2026-12-07T23:30:00Z");
        InMemoryNotificationRepo repo = new InMemoryNotificationRepo();
        repo.upsertPreference(new NotificationPreference(
                UUID.randomUUID(), USER_ACTIVE, PROJECT_ID,
                EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL),
                NotificationPreference.DEFAULT_EVENT_TYPES,
                NotificationSeverity.MEDIUM,
                true, "22:00", "07:00", "UTC", true,
                quietInstant, quietInstant, 0L
        ));
        List<RealtimeStreamPort.RealtimeStreamEvent> sseEvents = new CopyOnWriteArrayList<>();
        NotificationRoutingService router = new NotificationRoutingService(
                repo, stubAccessPort(), stubUserLookup(), new NotificationTemplateService(),
                new NoOpEvents(), (p, e) -> sseEvents.add(e), testConfig(true), new NoOpMetrics(),
                Clock.fixed(quietInstant, ZoneOffset.UTC)
        );

        UUID sourceEventId = UUID.randomUUID();
        NotificationTriggerEvent highEvent = new NotificationTriggerEvent(
                sourceEventId, "INCIDENT_CREATED", PROJECT_ID, UUID.randomUUID(), "PRODUCTION",
                "INCIDENT", UUID.randomUUID(), UUID.randomUUID(), "INC-99", NotificationSeverity.HIGH,
                null, null, "DB timeout", "HikariPool exhausted", "/projects/" + PROJECT_ID + "/incidents/99",
                "corr-99", quietInstant, Map.of()
        );

        int created = router.processTriggerEvent(highEvent);
        // Active user gets IN_APP SENT, EMAIL SUPPRESSED by quiet hours; disabled user ignored
        assertThat(created).isEqualTo(1);
        assertThat(repo.notifications).hasSize(1);
        assertThat(repo.deliveries.values()).anyMatch(d -> d.getChannelType() == NotificationChannel.EMAIL
                && d.getStatus() == DeliveryStatus.SUPPRESSED);
        assertThat(sseEvents).hasSize(2); // project stream + NOTIFICATION_CREATED event

        // Replaying identical event is deduplicated idempotently
        assertThat(router.processTriggerEvent(highEvent)).isEqualTo(0);
        assertThat(repo.notifications).hasSize(1);

        // Delivery retry transitions cleanly to RETRY_SCHEDULED then SENT on recovery
        NotificationDelivery pendingWebhook = NotificationDelivery.createPending(
                "wh-1", PROJECT_ID, null, null, UUID.randomUUID(),
                "INCIDENT_CREATED", UUID.randomUUID(), NotificationChannel.WEBHOOK,
                "webhook:ops", "Subject", "Body", null, "{\"ok\":true}", 2, quietInstant
        );
        repo.insertDeliveryIgnoreConflict(pendingWebhook);
        ProjectNotificationIntegration intCfg = new ProjectNotificationIntegration(
                pendingWebhook.getIntegrationId(), PROJECT_ID, NotificationChannel.WEBHOOK, "Ops Webhook",
                "https://hooks.example.com/ops", "whsec_secret", NotificationPreference.DEFAULT_EVENT_TYPES,
                NotificationSeverity.MEDIUM, true, USER_ACTIVE, quietInstant, quietInstant, 0L
        );
        repo.saveIntegration(intCfg);

        AtomicReference<Boolean> failNext = new AtomicReference<>(true);
        NotificationChannelSenderPort flakyWebhookSender = new NotificationChannelSenderPort() {
            @Override public boolean supports(NotificationChannel c) { return c == NotificationChannel.WEBHOOK; }
            @Override public ChannelSendOutcome send(NotificationDelivery d, String url, ProjectNotificationIntegration i) {
                if (failNext.get()) {
                    throw new NotificationDeliveryException("WEBHOOK_HTTP_503", "503 unavailable", true);
                }
                return new ChannelSendOutcome(true, "200", "ok");
            }
        };
        NotificationDeliveryExecutionService executor = new NotificationDeliveryExecutionService(
                repo, List.of(flakyWebhookSender), stubUserLookup(), new PlainCipher(),
                new NoOpEvents(), testConfig(true), new NoOpMetrics(), noopTx(), Clock.fixed(quietInstant, ZoneOffset.UTC)
        );
        executor.executeDeliveryById(pendingWebhook.getId(), "w-1");
        assertThat(repo.deliveries.get(pendingWebhook.getId()).getStatus()).isEqualTo(DeliveryStatus.RETRY_SCHEDULED);

        failNext.set(false);
        executor.executeDeliveryById(pendingWebhook.getId(), "w-2");
        assertThat(repo.deliveries.get(pendingWebhook.getId()).getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(repo.attempts).hasSize(2);
    }

    @Test
    void emailSmtpChannelDeliversValidMimeOverLocalSocket() throws Exception {
        StringBuilder receivedData = new StringBuilder();
        try (PipedReader clientInRaw = new PipedReader();
             PipedWriter serverOutRaw = new PipedWriter(clientInRaw);
             PipedReader serverInRaw = new PipedReader();
             PipedWriter clientOutRaw = new PipedWriter(serverInRaw)) {

            Thread smtpThread = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(serverInRaw);
                     BufferedWriter out = new BufferedWriter(serverOutRaw)) {
                    out.write("220 localhost SMTP Mock\r\n"); out.flush();
                    String line;
                    boolean inData = false;
                    while ((line = in.readLine()) != null) {
                        if (inData) {
                            if (".".equals(line)) {
                                inData = false;
                                out.write("250 OK\r\n"); out.flush();
                            } else {
                                receivedData.append(line).append('\n');
                            }
                        } else if (line.startsWith("EHLO")) {
                            out.write("250-localhost\r\n250 OK\r\n"); out.flush();
                        } else if (line.startsWith("MAIL FROM") || line.startsWith("RCPT TO")) {
                            out.write("250 OK\r\n"); out.flush();
                        } else if ("DATA".equals(line)) {
                            inData = true;
                            out.write("354 Start mail input\r\n"); out.flush();
                        } else if ("QUIT".equals(line)) {
                            out.write("221 Bye\r\n"); out.flush();
                            break;
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            smtpThread.start();

            NotificationProperties props = new NotificationProperties();
            props.getEmail().setEnabled(true);
            props.getEmail().setSmtpHost("127.0.0.1");
            props.getEmail().setSmtpPort(1025);

            EmailNotificationChannelAdapter adapter = new EmailNotificationChannelAdapter(props);
            NotificationDelivery delivery = NotificationDelivery.createPending(
                    "smtp-1", PROJECT_ID, UUID.randomUUID(), USER_ACTIVE, null,
                    "INCIDENT_CREATED", UUID.randomUUID(), NotificationChannel.EMAIL,
                    "o***@incidentiq.dev", "[CRITICAL] DB Down", "Plain body", "<html><body>HTML</body></html>",
                    null, 3, Instant.now()
            );
            NotificationChannelSenderPort.ChannelSendOutcome outcome = adapter.deliverOverStreams(
                    new BufferedReader(clientInRaw),
                    new BufferedWriter(clientOutRaw),
                    null,
                    props.getEmail(),
                    5000,
                    "IncidentIQ",
                    "noreply@incidentiq.local",
                    "owner@incidentiq.dev",
                    delivery.getSubject(),
                    delivery
            );
            assertThat(outcome.delivered()).isTrue();
            smtpThread.join(3000);
            assertThat(receivedData.toString()).contains("multipart/alternative").contains("Subject:");
        }
    }

    private ProjectAccessPort stubAccessPort() {
        return new ProjectAccessPort() {
            @Override public ProjectAccessContext requireAccess(UUID p, UUID u, ProjectPermission perm) {
                return new ProjectAccessContext(p, ProjectStatus.ACTIVE, ProjectRole.OWNER);
            }
            @Override public Optional<ProjectStatus> findProjectStatus(UUID p) { return Optional.of(ProjectStatus.ACTIVE); }
            @Override public Optional<ProjectRole> findMemberRole(UUID p, UUID u) { return Optional.of(ProjectRole.OWNER); }
            @Override public List<ProjectMemberSummary> listProjectMemberSummaries(UUID p) {
                return List.of(
                        new ProjectMemberSummary(USER_ACTIVE, ProjectRole.OWNER),
                        new ProjectMemberSummary(USER_DISABLED, ProjectRole.RESPONDER)
                );
            }
            @Override public Optional<String> findProjectName(UUID p) { return Optional.of("Checkout Platform"); }
        };
    }

    private UserLookupPort stubUserLookup() {
        return new UserLookupPort() {
            @Override public Optional<UserIdentityView> findIdentityByEmail(Email e) { return Optional.empty(); }
            @Override public Optional<UserIdentityView> findIdentityById(UserId id) {
                return Optional.ofNullable(map().get(id.value()));
            }
            @Override public Map<UUID, UserIdentityView> findIdentitiesByIds(Collection<UUID> ids) { return map(); }
            private Map<UUID, UserIdentityView> map() {
                return Map.of(
                        USER_ACTIVE, new UserIdentityView(USER_ACTIVE, "Active", "Owner", "owner@incidentiq.dev", UserStatus.ACTIVE),
                        USER_DISABLED, new UserIdentityView(USER_DISABLED, "Disabled", "User", "disabled@incidentiq.dev", UserStatus.DISABLED)
                );
            }
        };
    }

    private NotificationConfigPort testConfig(boolean enabled) {
        return new NotificationConfigPort() {
            @Override public boolean isNotificationsEnabled() { return enabled; }
            @Override public String appBaseUrl() { return "http://localhost:5173"; }
            @Override public String consumerGroupId() { return "cg"; }
            @Override public int consumerConcurrency() { return 1; }
            @Override public boolean isEmailEnabled() { return true; }
            @Override public boolean isSlackEnabled() { return true; }
            @Override public boolean isWebhookEnabled() { return true; }
            @Override public boolean isWebhookAllowPrivateTargets() { return true; }
            @Override public Duration webhookTimeout() { return Duration.ofSeconds(2); }
            @Override public Duration slackTimeout() { return Duration.ofSeconds(2); }
            @Override public Duration emailTimeout() { return Duration.ofSeconds(2); }
            @Override public int maxConcurrentDeliveryWorkers() { return 2; }
            @Override public Duration deliveryPollInterval() { return Duration.ofSeconds(1); }
            @Override public Duration deliveryLeaseDuration() { return Duration.ofSeconds(30); }
            @Override public int deliveryMaxAttempts() { return 3; }
            @Override public Duration deliveryInitialBackoff() { return Duration.ofMillis(100); }
            @Override public Duration deliveryMaxBackoff() { return Duration.ofSeconds(5); }
        };
    }

    private TransactionTemplate noopTx() {
        return new TransactionTemplate() {
            @Override public <T> T execute(TransactionCallback<T> action) { return action.doInTransaction(new SimpleTransactionStatus()); }
            @Override public void executeWithoutResult(java.util.function.Consumer<TransactionStatus> action) { action.accept(new SimpleTransactionStatus()); }
        };
    }

    private static final class PlainCipher implements SecretCipherPort {
        @Override public String encrypt(String p) { return p; }
        @Override public String decrypt(String c) { return c; }
    }

    private static final class NoOpEvents implements NotificationEventPublisherPort {
        @Override public void publishRequested(NotificationDelivery d, long s) {}
        @Override public void publishCompleted(NotificationDelivery d, long s) {}
        @Override public void publishFailed(NotificationDelivery d, long s) {}
    }

    private static final class NoOpMetrics implements NotificationMetricsPort {
        @Override public void recordNotificationCreated(String e) {}
        @Override public void recordDeliveryEnqueued(String c) {}
        @Override public void recordDeliverySuppressed(String c) {}
        @Override public void recordDeliverySent(String c, Duration d) {}
        @Override public void recordDeliveryFailed(String c, String ec) {}
        @Override public void recordDeliveryDeadLetter(String c) {}
    }

    private static final class InMemoryNotificationRepo implements NotificationRepositoryPort {
        final Map<UUID, Notification> notifications = new ConcurrentHashMap<>();
        final Map<String, UUID> notifDedup = new ConcurrentHashMap<>();
        final Map<String, NotificationPreference> prefs = new ConcurrentHashMap<>();
        final Map<UUID, ProjectNotificationIntegration> integrations = new ConcurrentHashMap<>();
        final Map<UUID, NotificationDelivery> deliveries = new ConcurrentHashMap<>();
        final Map<String, UUID> deliveryDedup = new ConcurrentHashMap<>();
        final List<NotificationDeliveryAttempt> attempts = new ArrayList<>();

        @Override public boolean insertNotificationIgnoreConflict(Notification n) {
            String k = n.getProjectId() + "|" + n.getRecipientUserId() + "|" + n.getSourceEventId() + "|" + n.getEventType();
            if (notifDedup.putIfAbsent(k, n.getId()) != null) return false;
            notifications.put(n.getId(), n);
            return true;
        }
        @Override public List<Notification> findUserNotifications(UUID u, UUID p, NotificationReadStatus s, int page, int size) { return List.copyOf(notifications.values()); }
        @Override public long countUserNotifications(UUID u, UUID p, NotificationReadStatus s) { return notifications.size(); }
        @Override public long countUnreadNotifications(UUID u, UUID p) { return notifications.size(); }
        @Override public Optional<Notification> findNotificationByIdForUser(UUID id, UUID u) { return Optional.ofNullable(notifications.get(id)); }
        @Override public boolean markNotificationRead(UUID id, UUID u, Instant r) { return true; }
        @Override public int markAllNotificationsRead(UUID u, UUID p, Instant r) { return 0; }
        @Override public Optional<NotificationPreference> findPreference(UUID u, UUID p) { return Optional.ofNullable(prefs.get(u + "|" + p)); }
        @Override public NotificationPreference upsertPreference(NotificationPreference p) { prefs.put(p.getUserId() + "|" + p.getProjectId(), p); return p; }
        @Override public ProjectNotificationIntegration saveIntegration(ProjectNotificationIntegration i) { integrations.put(i.getId(), i); return i; }
        @Override public boolean updateIntegrationWithExpectedVersion(ProjectNotificationIntegration i, long ev) { integrations.put(i.getId(), i); return true; }
        @Override public Optional<ProjectNotificationIntegration> findIntegrationById(UUID p, UUID id) { return Optional.ofNullable(integrations.get(id)); }
        @Override public List<ProjectNotificationIntegration> findIntegrationsByProject(UUID p) { return List.copyOf(integrations.values()); }
        @Override public boolean deleteIntegration(UUID p, UUID id) { return integrations.remove(id) != null; }
        @Override public boolean insertDeliveryIgnoreConflict(NotificationDelivery d) {
            if (deliveryDedup.putIfAbsent(d.getIdempotencyKey(), d.getId()) != null) return false;
            deliveries.put(d.getId(), d);
            return true;
        }
        @Override public Optional<NotificationDelivery> findDeliveryById(UUID p, UUID id) { return Optional.ofNullable(deliveries.get(id)); }
        @Override public List<NotificationDelivery> findDeliveriesByProject(UUID p, int page, int size) { return List.copyOf(deliveries.values()); }
        @Override public long countDeliveriesByProject(UUID p) { return deliveries.size(); }
        @Override public List<NotificationDelivery> claimPendingBatch(String w, UUID t, Instant n, Instant l, int lim) { return List.of(); }
        @Override public Optional<NotificationDelivery> claimSpecificDelivery(UUID id, String w, UUID t, Instant n, Instant l) {
            NotificationDelivery d = deliveries.get(id);
            if (d == null || (d.getStatus() != DeliveryStatus.PENDING && d.getStatus() != DeliveryStatus.RETRY_SCHEDULED)) return Optional.empty();
            d.claim(w, t, l, n);
            return Optional.of(d);
        }
        @Override public int recoverExpiredLeases(Instant n, Instant next, int l) { return 0; }
        @Override public boolean updateDeliveryWithLeaseCheck(NotificationDelivery d, UUID t, long ev) { deliveries.put(d.getId(), d); return true; }
        @Override public boolean updateDeliveryWithExpectedVersion(NotificationDelivery d, long ev) { deliveries.put(d.getId(), d); return true; }
        @Override public void insertDeliveryAttempt(NotificationDeliveryAttempt a) { attempts.add(a); }
        @Override public List<NotificationDeliveryAttempt> findAttemptsByDeliveryId(UUID id) { return List.copyOf(attempts); }
    }
}
