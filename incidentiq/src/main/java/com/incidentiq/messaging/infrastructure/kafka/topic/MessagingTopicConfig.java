package com.incidentiq.messaging.infrastructure.kafka.topic;

import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Explicit topic provisioning for local/test environments.
 * Disabled in production ({@code auto-create: false}) where Terraform/ops manage topics with RF=3, min.insync.replicas=2.
 */
@Configuration
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = {"enabled", "topics.auto-create"}, havingValue = "true")
public class MessagingTopicConfig {

    @Bean
    public NewTopic logsIngestedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getLogsIngested())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic logsDeadLetterTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getLogsDeadLetter())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getDeadLetterRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic incidentsDetectedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getIncidentsDetected())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic incidentsDetectedDeadLetterTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getIncidentsDetectedDeadLetter())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getDeadLetterRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic incidentsCreatedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getIncidentsCreated())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic incidentsUpdatedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getIncidentsUpdated())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic analysisRequestedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getAnalysisRequested())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic analysisRequestedDeadLetterTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getAnalysisRequestedDeadLetter())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getDeadLetterRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic analysisCompletedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getAnalysisCompleted())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic analysisFailedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getAnalysisFailed())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic knowledgeIndexingRequestedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getKnowledgeIndexingRequested())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic knowledgeIndexingRequestedDeadLetterTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getKnowledgeIndexingRequestedDeadLetter())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getDeadLetterRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic knowledgeIndexingCompletedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getKnowledgeIndexingCompleted())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic knowledgeIndexingFailedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getKnowledgeIndexingFailed())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic knowledgeDeletedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getKnowledgeDeleted())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic notificationsRequestedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getNotificationsRequested())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic notificationsRequestedDeadLetterTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getNotificationsRequestedDeadLetter())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getDeadLetterRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic notificationsCompletedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getNotificationsCompleted())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }

    @Bean
    public NewTopic notificationsFailedTopic(MessagingProperties properties) {
        MessagingProperties.Topics topics = properties.getTopics();
        return TopicBuilder.name(topics.getNotificationsFailed())
                .partitions(topics.getPartitions())
                .replicas(topics.getReplicationFactor())
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(topics.getRetention().toMillis()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(topics.getMaxMessageBytes()))
                .build();
    }
}
