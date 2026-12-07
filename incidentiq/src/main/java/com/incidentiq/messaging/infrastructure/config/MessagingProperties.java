package com.incidentiq.messaging.infrastructure.config;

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
@ConfigurationProperties(prefix = "incidentiq.messaging")
public class MessagingProperties {

    private boolean enabled = true;

    @Min(1024)
    private int maxEventBytes = 65536;

    @Min(1)
    private int maxReplayCount = 5;

    @Valid
    private final Topics topics = new Topics();

    @Valid
    private final Producer producer = new Producer();

    @Valid
    private final Outbox outbox = new Outbox();

    @Valid
    private final Consumer consumer = new Consumer();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxEventBytes() {
        return maxEventBytes;
    }

    public void setMaxEventBytes(int maxEventBytes) {
        this.maxEventBytes = maxEventBytes;
    }

    public int getMaxReplayCount() {
        return maxReplayCount;
    }

    public void setMaxReplayCount(int maxReplayCount) {
        this.maxReplayCount = maxReplayCount;
    }

    public Topics getTopics() {
        return topics;
    }

    public Producer getProducer() {
        return producer;
    }

    public Outbox getOutbox() {
        return outbox;
    }

    public Consumer getConsumer() {
        return consumer;
    }

    public static class Topics {
        @NotBlank
        private String logsIngested = "incidentiq.logs.ingested.v1";
        @NotBlank
        private String logsDeadLetter = "incidentiq.logs.ingested.v1.DLT";
        @NotBlank
        private String incidentsDetected = "incidentiq.incidents.detected.v1";
        @NotBlank
        private String incidentsDetectedDeadLetter = "incidentiq.incidents.detected.v1.DLT";
        @NotBlank
        private String incidentsCreated = "incidentiq.incidents.created.v1";
        @NotBlank
        private String incidentsUpdated = "incidentiq.incidents.updated.v1";
        @NotBlank
        private String analysisRequested = "incidentiq.analysis.requested.v1";
        @NotBlank
        private String analysisRequestedDeadLetter = "incidentiq.analysis.requested.v1.DLT";
        @NotBlank
        private String analysisCompleted = "incidentiq.analysis.completed.v1";
        @NotBlank
        private String analysisFailed = "incidentiq.analysis.failed.v1";
        @NotBlank
        private String knowledgeIndexingRequested = "incidentiq.knowledge.indexing.requested.v1";
        @NotBlank
        private String knowledgeIndexingRequestedDeadLetter = "incidentiq.knowledge.indexing.requested.v1.DLT";
        @NotBlank
        private String knowledgeIndexingCompleted = "incidentiq.knowledge.indexing.completed.v1";
        @NotBlank
        private String knowledgeIndexingFailed = "incidentiq.knowledge.indexing.failed.v1";
        @NotBlank
        private String knowledgeDeleted = "incidentiq.knowledge.deleted.v1";
        @NotBlank
        private String notificationsRequested = "incidentiq.notifications.requested.v1";
        @NotBlank
        private String notificationsRequestedDeadLetter = "incidentiq.notifications.requested.v1.DLT";
        @NotBlank
        private String notificationsCompleted = "incidentiq.notifications.completed.v1";
        @NotBlank
        private String notificationsFailed = "incidentiq.notifications.failed.v1";
        private boolean autoCreate = true;
        @Min(1)
        private int partitions = 3;
        @Min(1)
        private int replicationFactor = 1;
        @NotNull
        private Duration retention = Duration.ofDays(7);
        @NotNull
        private Duration deadLetterRetention = Duration.ofDays(14);
        @Min(1024)
        private int maxMessageBytes = 1_048_576;

        public String getLogsIngested() { return logsIngested; }
        public void setLogsIngested(String logsIngested) { this.logsIngested = logsIngested; }
        public String getLogsDeadLetter() { return logsDeadLetter; }
        public void setLogsDeadLetter(String logsDeadLetter) { this.logsDeadLetter = logsDeadLetter; }
        public String getIncidentsDetected() { return incidentsDetected; }
        public void setIncidentsDetected(String incidentsDetected) { this.incidentsDetected = incidentsDetected; }
        public String getIncidentsDetectedDeadLetter() { return incidentsDetectedDeadLetter; }
        public void setIncidentsDetectedDeadLetter(String incidentsDetectedDeadLetter) { this.incidentsDetectedDeadLetter = incidentsDetectedDeadLetter; }
        public String getIncidentsCreated() { return incidentsCreated; }
        public void setIncidentsCreated(String incidentsCreated) { this.incidentsCreated = incidentsCreated; }
        public String getIncidentsUpdated() { return incidentsUpdated; }
        public void setIncidentsUpdated(String incidentsUpdated) { this.incidentsUpdated = incidentsUpdated; }
        public String getAnalysisRequested() { return analysisRequested; }
        public void setAnalysisRequested(String analysisRequested) { this.analysisRequested = analysisRequested; }
        public String getAnalysisRequestedDeadLetter() { return analysisRequestedDeadLetter; }
        public void setAnalysisRequestedDeadLetter(String analysisRequestedDeadLetter) { this.analysisRequestedDeadLetter = analysisRequestedDeadLetter; }
        public String getAnalysisCompleted() { return analysisCompleted; }
        public void setAnalysisCompleted(String analysisCompleted) { this.analysisCompleted = analysisCompleted; }
        public String getAnalysisFailed() { return analysisFailed; }
        public void setAnalysisFailed(String analysisFailed) { this.analysisFailed = analysisFailed; }
        public String getKnowledgeIndexingRequested() { return knowledgeIndexingRequested; }
        public void setKnowledgeIndexingRequested(String knowledgeIndexingRequested) { this.knowledgeIndexingRequested = knowledgeIndexingRequested; }
        public String getKnowledgeIndexingRequestedDeadLetter() { return knowledgeIndexingRequestedDeadLetter; }
        public void setKnowledgeIndexingRequestedDeadLetter(String knowledgeIndexingRequestedDeadLetter) { this.knowledgeIndexingRequestedDeadLetter = knowledgeIndexingRequestedDeadLetter; }
        public String getKnowledgeIndexingCompleted() { return knowledgeIndexingCompleted; }
        public void setKnowledgeIndexingCompleted(String knowledgeIndexingCompleted) { this.knowledgeIndexingCompleted = knowledgeIndexingCompleted; }
        public String getKnowledgeIndexingFailed() { return knowledgeIndexingFailed; }
        public void setKnowledgeIndexingFailed(String knowledgeIndexingFailed) { this.knowledgeIndexingFailed = knowledgeIndexingFailed; }
        public String getKnowledgeDeleted() { return knowledgeDeleted; }
        public void setKnowledgeDeleted(String knowledgeDeleted) { this.knowledgeDeleted = knowledgeDeleted; }
        public String getNotificationsRequested() { return notificationsRequested; }
        public void setNotificationsRequested(String notificationsRequested) { this.notificationsRequested = notificationsRequested; }
        public String getNotificationsRequestedDeadLetter() { return notificationsRequestedDeadLetter; }
        public void setNotificationsRequestedDeadLetter(String notificationsRequestedDeadLetter) { this.notificationsRequestedDeadLetter = notificationsRequestedDeadLetter; }
        public String getNotificationsCompleted() { return notificationsCompleted; }
        public void setNotificationsCompleted(String notificationsCompleted) { this.notificationsCompleted = notificationsCompleted; }
        public String getNotificationsFailed() { return notificationsFailed; }
        public void setNotificationsFailed(String notificationsFailed) { this.notificationsFailed = notificationsFailed; }
        public boolean isAutoCreate() { return autoCreate; }
        public void setAutoCreate(boolean autoCreate) { this.autoCreate = autoCreate; }
        public int getPartitions() { return partitions; }
        public void setPartitions(int partitions) { this.partitions = partitions; }
        public int getReplicationFactor() { return replicationFactor; }
        public void setReplicationFactor(int replicationFactor) { this.replicationFactor = replicationFactor; }
        public Duration getRetention() { return retention; }
        public void setRetention(Duration retention) { this.retention = retention; }
        public Duration getDeadLetterRetention() { return deadLetterRetention; }
        public void setDeadLetterRetention(Duration deadLetterRetention) { this.deadLetterRetention = deadLetterRetention; }
        public int getMaxMessageBytes() { return maxMessageBytes; }
        public void setMaxMessageBytes(int maxMessageBytes) { this.maxMessageBytes = maxMessageBytes; }
    }

    public static class Producer {
        @NotBlank
        private String clientId = "incidentiq-outbox-producer";
        @NotBlank
        private String acks = "all";
        private boolean enableIdempotence = true;
        @Min(0)
        private int retries = 5;
        @Min(1)
        @Max(5)
        private int maxInFlightRequests = 5;
        @NotNull
        private Duration requestTimeout = Duration.ofSeconds(5);
        @NotNull
        private Duration deliveryTimeout = Duration.ofSeconds(15);
        @NotNull
        private Duration sendTimeout = Duration.ofSeconds(5);
        @Min(0)
        private int batchSize = 32768;
        @NotNull
        private Duration linger = Duration.ofMillis(10);
        @NotBlank
        private String compressionType = "lz4";
        @Min(1024)
        private int maxRequestSize = 1_048_576;

        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getAcks() { return acks; }
        public void setAcks(String acks) { this.acks = acks; }
        public boolean isEnableIdempotence() { return enableIdempotence; }
        public void setEnableIdempotence(boolean enableIdempotence) { this.enableIdempotence = enableIdempotence; }
        public int getRetries() { return retries; }
        public void setRetries(int retries) { this.retries = retries; }
        public int getMaxInFlightRequests() { return maxInFlightRequests; }
        public void setMaxInFlightRequests(int maxInFlightRequests) { this.maxInFlightRequests = maxInFlightRequests; }
        public Duration getRequestTimeout() { return requestTimeout; }
        public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
        public Duration getDeliveryTimeout() { return deliveryTimeout; }
        public void setDeliveryTimeout(Duration deliveryTimeout) { this.deliveryTimeout = deliveryTimeout; }
        public Duration getSendTimeout() { return sendTimeout; }
        public void setSendTimeout(Duration sendTimeout) { this.sendTimeout = sendTimeout; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
        public Duration getLinger() { return linger; }
        public void setLinger(Duration linger) { this.linger = linger; }
        public String getCompressionType() { return compressionType; }
        public void setCompressionType(String compressionType) { this.compressionType = compressionType; }
        public int getMaxRequestSize() { return maxRequestSize; }
        public void setMaxRequestSize(int maxRequestSize) { this.maxRequestSize = maxRequestSize; }
    }

    public static class Outbox {
        private boolean enabled = true;
        @NotNull
        private Duration pollInterval = Duration.ofSeconds(1);
        @Min(1)
        @Max(1000)
        private int batchSize = 100;
        @Min(1)
        @Max(64)
        private int maxConcurrentSends = 8;
        @NotNull
        private Duration claimDuration = Duration.ofSeconds(60);
        @Min(1)
        private int maxAttempts = 10;
        @NotNull
        private Duration initialBackoff = Duration.ofSeconds(1);
        @NotNull
        private Duration maxBackoff = Duration.ofMinutes(5);
        @Min(1)
        private long backlogWarningThreshold = 10_000;
        @NotNull
        private Duration publishedRetention = Duration.ofDays(7);
        @Min(10)
        private int cleanupBatchSize = 500;
        @NotNull
        private Duration cleanupFixedDelay = Duration.ofHours(1);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Duration getPollInterval() { return pollInterval; }
        public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
        public int getMaxConcurrentSends() { return maxConcurrentSends; }
        public void setMaxConcurrentSends(int maxConcurrentSends) { this.maxConcurrentSends = maxConcurrentSends; }
        public Duration getClaimDuration() { return claimDuration; }
        public void setClaimDuration(Duration claimDuration) { this.claimDuration = claimDuration; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        public Duration getInitialBackoff() { return initialBackoff; }
        public void setInitialBackoff(Duration initialBackoff) { this.initialBackoff = initialBackoff; }
        public Duration getMaxBackoff() { return maxBackoff; }
        public void setMaxBackoff(Duration maxBackoff) { this.maxBackoff = maxBackoff; }
        public long getBacklogWarningThreshold() { return backlogWarningThreshold; }
        public void setBacklogWarningThreshold(long backlogWarningThreshold) { this.backlogWarningThreshold = backlogWarningThreshold; }
        public Duration getPublishedRetention() { return publishedRetention; }
        public void setPublishedRetention(Duration publishedRetention) { this.publishedRetention = publishedRetention; }
        public int getCleanupBatchSize() { return cleanupBatchSize; }
        public void setCleanupBatchSize(int cleanupBatchSize) { this.cleanupBatchSize = cleanupBatchSize; }
        public Duration getCleanupFixedDelay() { return cleanupFixedDelay; }
        public void setCleanupFixedDelay(Duration cleanupFixedDelay) { this.cleanupFixedDelay = cleanupFixedDelay; }
    }

    public static class Consumer {
        private boolean enabled = true;
        @NotBlank
        private String groupId = "incidentiq-log-processing-v1";
        @Min(1)
        @Max(32)
        private int concurrency = 3;
        @Min(1)
        private int maxPollRecords = 50;
        @NotNull
        private Duration maxPollInterval = Duration.ofMinutes(5);
        @Min(0)
        private int maxRetries = 3;
        @NotNull
        private Duration initialBackoff = Duration.ofSeconds(1);
        @NotNull
        private Duration maxBackoff = Duration.ofSeconds(30);
        @NotNull
        private Duration receiptRetention = Duration.ofDays(30);
        @Min(10)
        private int receiptCleanupBatchSize = 500;
        @NotNull
        private Duration receiptCleanupFixedDelay = Duration.ofHours(6);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
        public int getMaxPollRecords() { return maxPollRecords; }
        public void setMaxPollRecords(int maxPollRecords) { this.maxPollRecords = maxPollRecords; }
        public Duration getMaxPollInterval() { return maxPollInterval; }
        public void setMaxPollInterval(Duration maxPollInterval) { this.maxPollInterval = maxPollInterval; }
        public int getMaxRetries() { return maxRetries; }
        public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
        public Duration getInitialBackoff() { return initialBackoff; }
        public void setInitialBackoff(Duration initialBackoff) { this.initialBackoff = initialBackoff; }
        public Duration getMaxBackoff() { return maxBackoff; }
        public void setMaxBackoff(Duration maxBackoff) { this.maxBackoff = maxBackoff; }
        public Duration getReceiptRetention() { return receiptRetention; }
        public void setReceiptRetention(Duration receiptRetention) { this.receiptRetention = receiptRetention; }
        public int getReceiptCleanupBatchSize() { return receiptCleanupBatchSize; }
        public void setReceiptCleanupBatchSize(int receiptCleanupBatchSize) { this.receiptCleanupBatchSize = receiptCleanupBatchSize; }
        public Duration getReceiptCleanupFixedDelay() { return receiptCleanupFixedDelay; }
        public void setReceiptCleanupFixedDelay(Duration receiptCleanupFixedDelay) { this.receiptCleanupFixedDelay = receiptCleanupFixedDelay; }
    }
}
