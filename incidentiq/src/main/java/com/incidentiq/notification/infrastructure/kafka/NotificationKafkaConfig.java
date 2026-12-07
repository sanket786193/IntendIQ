package com.incidentiq.notification.infrastructure.kafka;

import com.incidentiq.notification.infrastructure.config.NotificationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;

@Configuration
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "notification.enabled"}, havingValue = "true")
public class NotificationKafkaConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> notificationKafkaListenerContainerFactory(
            ConsumerFactory<String, String> incidentIqConsumerFactory,
            DefaultErrorHandler incidentIqKafkaErrorHandler,
            NotificationProperties properties
    ) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(incidentIqConsumerFactory);
        factory.setConcurrency(properties.getConsumer().getConcurrency());
        factory.setAutoStartup(true);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(15_000L);
        factory.setCommonErrorHandler(incidentIqKafkaErrorHandler);
        return factory;
    }
}
