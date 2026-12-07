package com.incidentiq.notification.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.notification")
public class NotificationProperties {

    private boolean enabled = true;

    @NotBlank
    private String appBaseUrl = "http://localhost:5173";

    @Valid
    private final Consumer consumer = new Consumer();
    @Valid
    private final Email email = new Email();
    @Valid
    private final Slack slack = new Slack();
    @Valid
    private final Webhook webhook = new Webhook();
    @Valid
    private final Delivery delivery = new Delivery();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getAppBaseUrl() { return appBaseUrl; }
    public void setAppBaseUrl(String appBaseUrl) { this.appBaseUrl = appBaseUrl; }
    public Consumer getConsumer() { return consumer; }
    public Email getEmail() { return email; }
    public Slack getSlack() { return slack; }
    public Webhook getWebhook() { return webhook; }
    public Delivery getDelivery() { return delivery; }

    public static class Consumer {
        @NotBlank
        private String groupId = "incidentiq-notification-events-v1";
        @Min(1) @Max(16)
        private int concurrency = 2;

        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    }

    public static class Email {
        private boolean enabled = true;
        private String smtpHost = "localhost";
        private int smtpPort = 1025;
        private String smtpUsername = "";
        private String smtpPassword = "";
        private boolean starttls = false;
        private boolean ssl = false;
        private String fromAddress = "noreply@incidentiq.local";
        private String fromName = "IncidentIQ Alerts";
        @NotNull
        private Duration timeout = Duration.ofSeconds(5);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getSmtpHost() { return smtpHost; }
        public void setSmtpHost(String smtpHost) { this.smtpHost = smtpHost; }
        public int getSmtpPort() { return smtpPort; }
        public void setSmtpPort(int smtpPort) { this.smtpPort = smtpPort; }
        public String getSmtpUsername() { return smtpUsername; }
        public void setSmtpUsername(String smtpUsername) { this.smtpUsername = smtpUsername; }
        public String getSmtpPassword() { return smtpPassword; }
        public void setSmtpPassword(String smtpPassword) { this.smtpPassword = smtpPassword; }
        public boolean isStarttls() { return starttls; }
        public void setStarttls(boolean starttls) { this.starttls = starttls; }
        public boolean isSsl() { return ssl; }
        public void setSsl(boolean ssl) { this.ssl = ssl; }
        public String getFromAddress() { return fromAddress; }
        public void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }
        public String getFromName() { return fromName; }
        public void setFromName(String fromName) { this.fromName = fromName; }
        public Duration getTimeout() { return timeout; }
        public void setTimeout(Duration timeout) { this.timeout = timeout; }
    }

    public static class Slack {
        private boolean enabled = false;
        @NotNull
        private Duration timeout = Duration.ofSeconds(5);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Duration getTimeout() { return timeout; }
        public void setTimeout(Duration timeout) { this.timeout = timeout; }
    }

    public static class Webhook {
        private boolean enabled = false;
        @NotNull
        private Duration timeout = Duration.ofSeconds(5);
        private boolean allowPrivateTargets = false;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Duration getTimeout() { return timeout; }
        public void setTimeout(Duration timeout) { this.timeout = timeout; }
        public boolean isAllowPrivateTargets() { return allowPrivateTargets; }
        public void setAllowPrivateTargets(boolean allowPrivateTargets) { this.allowPrivateTargets = allowPrivateTargets; }
    }

    public static class Delivery {
        @Min(1) @Max(32)
        private int maxConcurrentWorkers = 4;
        @NotNull
        private Duration pollInterval = Duration.ofSeconds(2);
        @NotNull
        private Duration leaseDuration = Duration.ofSeconds(60);
        @Min(1) @Max(10)
        private int maxAttempts = 5;
        @NotNull
        private Duration initialBackoff = Duration.ofSeconds(5);
        @NotNull
        private Duration maxBackoff = Duration.ofMinutes(5);

        public int getMaxConcurrentWorkers() { return maxConcurrentWorkers; }
        public void setMaxConcurrentWorkers(int maxConcurrentWorkers) { this.maxConcurrentWorkers = maxConcurrentWorkers; }
        public Duration getPollInterval() { return pollInterval; }
        public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
        public Duration getLeaseDuration() { return leaseDuration; }
        public void setLeaseDuration(Duration leaseDuration) { this.leaseDuration = leaseDuration; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        public Duration getInitialBackoff() { return initialBackoff; }
        public void setInitialBackoff(Duration initialBackoff) { this.initialBackoff = initialBackoff; }
        public Duration getMaxBackoff() { return maxBackoff; }
        public void setMaxBackoff(Duration maxBackoff) { this.maxBackoff = maxBackoff; }
    }
}
