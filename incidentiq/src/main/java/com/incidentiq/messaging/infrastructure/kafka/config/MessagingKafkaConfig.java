package com.incidentiq.messaging.infrastructure.kafka.config;

import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.domain.exception.NonRetryableEventException;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import com.incidentiq.messaging.infrastructure.kafka.error.KafkaDeadLetterRecoverer;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.MicrometerConsumerListener;
import org.springframework.kafka.core.MicrometerProducerListener;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import tools.jackson.databind.ObjectMapper;

/**
 * Configures Spring for Apache Kafka producer, consumer, Micrometer client binders,
 * manual immediate offset acknowledgment, bounded exponential retries, and controlled DLT recovery.
 */
@Configuration
@EnableKafka
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = "enabled", havingValue = "true")
public class MessagingKafkaConfig {

    @Bean
    public ProducerFactory<String, String> incidentIqProducerFactory(
            KafkaProperties kafkaProperties,
            MessagingProperties messagingProperties,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildProducerProperties());
        MessagingProperties.Producer p = messagingProperties.getProducer();
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.CLIENT_ID_CONFIG, p.getClientId());
        props.put(ProducerConfig.ACKS_CONFIG, p.getAcks());
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, p.isEnableIdempotence());
        props.put(ProducerConfig.RETRIES_CONFIG, p.getRetries());
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, p.getMaxInFlightRequests());
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, (int) p.getRequestTimeout().toMillis());
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, (int) p.getDeliveryTimeout().toMillis());
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, p.getBatchSize());
        props.put(ProducerConfig.LINGER_MS_CONFIG, (int) p.getLinger().toMillis());
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, p.getCompressionType());
        props.put(ProducerConfig.MAX_REQUEST_SIZE_CONFIG, p.getMaxRequestSize());

        DefaultKafkaProducerFactory<String, String> factory = new DefaultKafkaProducerFactory<>(props);
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            factory.addListener(new MicrometerProducerListener<>(registry));
        }
        return factory;
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    public ConsumerFactory<String, String> incidentIqConsumerFactory(
            KafkaProperties kafkaProperties,
            MessagingProperties messagingProperties,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildConsumerProperties());
        MessagingProperties.Consumer c = messagingProperties.getConsumer();
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, c.getGroupId());
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, c.getMaxPollRecords());
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, (int) c.getMaxPollInterval().toMillis());
        props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");

        DefaultKafkaConsumerFactory<String, String> factory = new DefaultKafkaConsumerFactory<>(props);
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            factory.addListener(new MicrometerConsumerListener<>(registry));
        }
        return factory;
    }

    @Bean
    public DefaultErrorHandler incidentIqKafkaErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            MessagingProperties properties,
            EventEnvelopeCodecPort codec,
            MessagingMetricsPort metrics,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        KafkaDeadLetterRecoverer recoverer = new KafkaDeadLetterRecoverer(
                kafkaTemplate, properties, codec, metrics, objectMapper, clock
        );
        MessagingProperties.Consumer cfg = properties.getConsumer();
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(cfg.getMaxRetries());
        backOff.setInitialInterval(Math.max(10L, cfg.getInitialBackoff().toMillis()));
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(Math.max(50L, cfg.getMaxBackoff().toMillis()));

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(NonRetryableEventException.class);
        errorHandler.setCommitRecovered(true);
        errorHandler.setRetryListeners((record, ex, deliveryAttempt) -> {
            if (deliveryAttempt > 1) {
                metrics.recordConsumerRetry();
            }
        });
        return errorHandler;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> incidentIqKafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            DefaultErrorHandler incidentIqKafkaErrorHandler,
            MessagingProperties properties
    ) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setConcurrency(properties.getConsumer().getConcurrency());
        factory.setAutoStartup(properties.isEnabled() && properties.getConsumer().isEnabled());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(15_000L);
        factory.setCommonErrorHandler(incidentIqKafkaErrorHandler);
        return factory;
    }
}
