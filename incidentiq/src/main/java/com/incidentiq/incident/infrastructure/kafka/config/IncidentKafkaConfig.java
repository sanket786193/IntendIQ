package com.incidentiq.incident.infrastructure.kafka.config;

import com.incidentiq.incident.infrastructure.config.IncidentProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;

@Configuration
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "incident.enabled"}, havingValue = "true")
public class IncidentKafkaConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> incidentKafkaListenerContainerFactory(
            ConsumerFactory<String, String> incidentIqConsumerFactory,
            DefaultErrorHandler incidentIqKafkaErrorHandler,
            IncidentProperties incidentProperties
    ) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(incidentIqConsumerFactory);
        factory.setConcurrency(incidentProperties.getConsumer().getConcurrency());
        factory.setAutoStartup(true);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(15_000L);
        factory.setCommonErrorHandler(incidentIqKafkaErrorHandler);
        return factory;
    }
}
