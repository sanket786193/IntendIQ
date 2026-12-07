package com.incidentiq.reliability.infrastructure.pubsub;

import com.incidentiq.reliability.application.port.RealtimeCrossInstanceBusPort;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Ephemeral Redis Pub/Sub cross-instance fan-out bus for SSE streams.
 * Falls back cleanly to local-only notification when Redis is disabled or temporarily unavailable.
 */
@Component
public class RedisPubSubCrossInstanceBus implements RealtimeCrossInstanceBusPort, MessageListener {

    public static final String CHANNEL_NAME = "incidentiq:v1:realtime:sse";
    private static final Logger log = LoggerFactory.getLogger(RedisPubSubCrossInstanceBus.class);

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectProvider<RedisMessageListenerContainer> listenerContainerProvider;
    private final ObjectMapper objectMapper;
    private final ReliabilityProperties properties;
    private final List<Consumer<RealtimeFanOutMessage>> subscribers = new CopyOnWriteArrayList<>();

    public RedisPubSubCrossInstanceBus(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<RedisMessageListenerContainer> listenerContainerProvider,
            ObjectMapper objectMapper,
            ReliabilityProperties properties
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.listenerContainerProvider = listenerContainerProvider;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @PostConstruct
    void bindListenerIfEnabled() {
        if (!properties.isRedisEnabled()) {
            return;
        }
        RedisMessageListenerContainer container = listenerContainerProvider.getIfAvailable();
        if (container != null) {
            container.addMessageListener(this, new ChannelTopic(CHANNEL_NAME));
        }
    }

    @Override
    public void publish(RealtimeFanOutMessage message) {
        if (message == null) {
            return;
        }
        if (!properties.isRedisEnabled()) {
            dispatchLocally(message);
            return;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            dispatchLocally(message);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(message);
            template.convertAndSend(CHANNEL_NAME, json);
        } catch (Exception ex) {
            log.debug("Redis SSE Pub/Sub publish degraded; falling back to local dispatch: {}", ex.getMessage());
            dispatchLocally(message);
        }
    }

    @Override
    public AutoCloseable subscribe(Consumer<RealtimeFanOutMessage> listener) {
        subscribers.add(listener);
        return () -> subscribers.remove(listener);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String json = new String(message.getBody(), StandardCharsets.UTF_8);
            RealtimeFanOutMessage parsed = objectMapper.readValue(json, RealtimeFanOutMessage.class);
            dispatchLocally(parsed);
        } catch (Exception ex) {
            log.debug("Ignoring malformed Redis SSE Pub/Sub payload: {}", ex.getMessage());
        }
    }

    private void dispatchLocally(RealtimeFanOutMessage message) {
        for (Consumer<RealtimeFanOutMessage> subscriber : subscribers) {
            try {
                subscriber.accept(message);
            } catch (Exception ex) {
                log.debug("SSE fan-out subscriber failed: {}", ex.getMessage());
            }
        }
    }
}
