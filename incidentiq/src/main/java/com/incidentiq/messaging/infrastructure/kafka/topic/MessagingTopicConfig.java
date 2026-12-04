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
}
