package com.incidentiq.reliability.infrastructure.lock;

import com.incidentiq.reliability.application.port.DistributedLockPort;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Advisory Redis lock using SET NX PX and atomic compare-and-delete Lua release.
 */
@Component
public class RedisDistributedLockAdapter implements DistributedLockPort {

    private static final Logger log = LoggerFactory.getLogger(RedisDistributedLockAdapter.class);
    private static final String RELEASE_LUA = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
              return redis.call('del', KEYS[1])
            else
              return 0
            end
            """;

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ReliabilityProperties properties;
    private final DefaultRedisScript<Long> releaseScript;
    private final ConcurrentHashMap<String, String> localLocks = new ConcurrentHashMap<>();

    public RedisDistributedLockAdapter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ReliabilityProperties properties
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.properties = properties;
        this.releaseScript = new DefaultRedisScript<>();
        this.releaseScript.setScriptText(RELEASE_LUA);
        this.releaseScript.setResultType(Long.class);
    }

    @Override
    public Optional<DistributedLockToken> tryAcquire(String lockKey, Duration ttl) {
        if (lockKey == null || lockKey.isBlank() || ttl == null || ttl.isZero() || ttl.isNegative()) {
            return Optional.empty();
        }
        String fullKey = "incidentiq:v1:lock:" + lockKey;
        String ownerToken = UUID.randomUUID().toString();

        if (!properties.isRedisEnabled()) {
            return localLocks.putIfAbsent(fullKey, ownerToken) == null
                    ? Optional.of(new DistributedLockToken(fullKey, ownerToken))
                    : Optional.empty();
        }

        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return Optional.empty();
        }
        try {
            Boolean acquired = template.opsForValue().setIfAbsent(fullKey, ownerToken, ttl);
            return Boolean.TRUE.equals(acquired)
                    ? Optional.of(new DistributedLockToken(fullKey, ownerToken))
                    : Optional.empty();
        } catch (Exception ex) {
            log.debug("Redis advisory lock acquire failed for key={}: {}", fullKey, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void release(DistributedLockToken token) {
        if (token == null) {
            return;
        }
        if (!properties.isRedisEnabled()) {
            localLocks.remove(token.key(), token.ownerToken());
            return;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            template.execute(releaseScript, List.of(token.key()), token.ownerToken());
        } catch (Exception ex) {
            log.debug("Redis advisory lock release failed for key={}: {}", token.key(), ex.getMessage());
        }
    }
}
