package com.incidentiq.detection.infrastructure.kafka.config;

import com.incidentiq.detection.infrastructure.config.DetectionProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;

@Configuration
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "detection.enabled"}, havingValue = "true")
public class DetectionKafkaConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> detectionKafkaListenerContainerFactory(
            ConsumerFactory<String, String> incidentIqConsumerFactory,
            DefaultErrorHandler incidentIqKafkaErrorHandler,
            DetectionProperties detectionProperties
    ) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(incidentIqConsumerFactory);
        factory.setConcurrency(detectionProperties.getConsumer().getConcurrency());
        factory.setAutoStartup(true);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(15_000L);
        factory.setCommonErrorHandler(incidentIqKafkaErrorHandler);
        return factory;
    }
}
