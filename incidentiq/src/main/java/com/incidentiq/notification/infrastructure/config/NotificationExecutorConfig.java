package com.incidentiq.notification.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@ConditionalOnProperty(prefix = "incidentiq.notification", name = "enabled", havingValue = "true")
public class NotificationExecutorConfig {

    @Bean(name = "notificationDeliveryWorkerExecutor")
    public AsyncTaskExecutor notificationDeliveryWorkerExecutor(NotificationProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int maxConc = Math.max(1, properties.getDelivery().getMaxConcurrentWorkers());
        executor.setCorePoolSize(maxConc);
        executor.setMaxPoolSize(maxConc);
        executor.setQueueCapacity(maxConc * 8);
        executor.setThreadNamePrefix("incidentiq-notif-worker-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);
        executor.initialize();
        return executor;
    }
}
