package com.incidentiq.analysis.infrastructure.kafka.config;

import com.incidentiq.analysis.infrastructure.config.AiAnalysisProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "ai.enabled"}, havingValue = "true")
public class AnalysisKafkaConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> analysisKafkaListenerContainerFactory(
            ConsumerFactory<String, String> incidentIqConsumerFactory,
            DefaultErrorHandler incidentIqKafkaErrorHandler,
            AiAnalysisProperties aiProperties
    ) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(incidentIqConsumerFactory);
        factory.setConcurrency(aiProperties.getConsumer().getConcurrency());
        factory.setAutoStartup(true);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(15_000L);
        factory.setCommonErrorHandler(incidentIqKafkaErrorHandler);
        return factory;
    }

    @Bean(name = "analysisWorkerExecutor")
    public AsyncTaskExecutor analysisWorkerExecutor(AiAnalysisProperties aiProperties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int maxConc = Math.max(1, aiProperties.getJobs().getMaxConcurrent());
        executor.setCorePoolSize(maxConc);
        executor.setMaxPoolSize(maxConc);
        executor.setQueueCapacity(maxConc * 8);
        executor.setThreadNamePrefix("incidentiq-ai-worker-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);
        executor.initialize();
        return executor;
    }
}
