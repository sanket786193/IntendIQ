package com.incidentiq.reliability.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis infrastructure wiring activated only when incidentiq.reliability.redis-enabled=true.
 */
@Configuration
public class RedisReliabilityConfig {

    @Bean(destroyMethod = "destroy")
    @ConditionalOnProperty(prefix = "incidentiq.reliability", name = "redis-enabled", havingValue = "true")
    public RedisMessageListenerContainer incidentiqRedisMessageListenerContainer(
            RedisConnectionFactory connectionFactory
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        return container;
    }
}
