package com.incidentiq.reliability.infrastructure.executor;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Isolated Spring-managed bounded worker pools (bulkheads) preventing slow AI/notification/ingestion
 * workloads from exhausting Tomcat request threads, while propagating MDC context (correlationId/trace).
 */
@Configuration
public class WorkloadBulkheadConfig {

    @Bean
    public TaskDecorator mdcPropagatingTaskDecorator() {
        return runnable -> {
            Map<String, String> capturedContext = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> previous = MDC.getCopyOfContextMap();
                if (capturedContext != null) {
                    MDC.setContextMap(capturedContext);
                } else {
                    MDC.clear();
                }
                try {
                    runnable.run();
                } finally {
                    if (previous != null) {
                        MDC.setContextMap(previous);
                    } else {
                        MDC.clear();
                    }
                }
            };
        };
    }

    @Bean(name = "aiBulkheadExecutor")
    public ThreadPoolTaskExecutor aiBulkheadExecutor(TaskDecorator mdcPropagatingTaskDecorator) {
        return buildPool("incidentiq-ai-", 2, 4, 24, mdcPropagatingTaskDecorator);
    }

    @Bean(name = "notificationBulkheadExecutor")
    public ThreadPoolTaskExecutor notificationBulkheadExecutor(TaskDecorator mdcPropagatingTaskDecorator) {
        return buildPool("incidentiq-notif-", 4, 8, 128, mdcPropagatingTaskDecorator);
    }

    @Bean(name = "maintenanceBulkheadExecutor")
    public ThreadPoolTaskExecutor maintenanceBulkheadExecutor(TaskDecorator mdcPropagatingTaskDecorator) {
        return buildPool("incidentiq-maint-", 2, 4, 64, mdcPropagatingTaskDecorator);
    }

    private ThreadPoolTaskExecutor buildPool(
            String prefix,
            int corePoolSize,
            int maxPoolSize,
            int queueCapacity,
            TaskDecorator decorator
    ) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix(prefix);
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setTaskDecorator(decorator);
        executor.initialize();
        return executor;
    }
}
