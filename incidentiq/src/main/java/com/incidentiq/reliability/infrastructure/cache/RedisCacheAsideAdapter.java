package com.incidentiq.reliability.infrastructure.cache;

import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Cache-aside Redis adapter with single-flight stampede protection, jittered TTLs,
 * and automatic fallback to PostgreSQL loaders whenever Redis is disabled or degraded.
 */
@Component
public class RedisCacheAsideAdapter implements DistributedCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheAsideAdapter.class);
    private static final int MAX_LOCK_STRIPES = 4096;

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectMapper objectMapper;
    private final ReliabilityProperties properties;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final Clock clock;
    private final ConcurrentHashMap<String, ReentrantLock> keyLocks = new ConcurrentHashMap<>();
    private final AtomicBoolean lastKnownHealthy = new AtomicBoolean(true);

    public RedisCacheAsideAdapter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectMapper objectMapper,
            ReliabilityProperties properties,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            Clock clock
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.meterRegistryProvider = meterRegistryProvider;
        this.clock = clock;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        if (!isCacheActive() || key == null || key.isBlank()) {
            return Optional.empty();
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return Optional.empty();
        }
        try {
            String raw = template.opsForValue().get(key);
            lastKnownHealthy.set(true);
            if (raw == null || raw.isBlank()) {
                recordMetric("miss", categoryFromKey(key));
                return Optional.empty();
            }
            T parsed = objectMapper.readValue(raw, type);
            recordMetric("hit", categoryFromKey(key));
            return Optional.ofNullable(parsed);
        } catch (Exception ex) {
            lastKnownHealthy.set(false);
            recordMetric("fallback", categoryFromKey(key));
            log.debug("Redis cache get degraded for key={}, falling back to source: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public <T> T getOrLoad(String key, Duration ttl, Class<T> type, Supplier<T> loader) {
        if (!isCacheActive() || key == null || key.isBlank()) {
            return loader.get();
        }
        Optional<T> cached = get(key, type);
        if (cached.isPresent()) {
            return cached.get();
        }

        ReentrantLock lock = acquireStripeLock(key);
        boolean locked = false;
        try {
            long timeoutMs = Math.max(10L, properties.getCache().getStampedeLockTimeout().toMillis());
            locked = lock.tryLock(timeoutMs, TimeUnit.MILLISECONDS);
            if (locked) {
                Optional<T> doubleChecked = get(key, type);
                if (doubleChecked.isPresent()) {
                    return doubleChecked.get();
                }
            }
            T loaded = loader.get();
            if (loaded != null) {
                put(key, loaded, ttl);
            }
            return loaded;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return loader.get();
        } finally {
            if (locked) {
                lock.unlock();
            }
        }
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        if (!isCacheActive() || key == null || key.isBlank() || value == null || ttl == null || ttl.isZero() || ttl.isNegative()) {
            return;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(value);
            Duration jittered = applyJitter(ttl, properties.getCache().getJitterRatio());
            template.opsForValue().set(key, payload, jittered);
            lastKnownHealthy.set(true);
        } catch (Exception ex) {
            lastKnownHealthy.set(false);
            recordMetric("write_error", categoryFromKey(key));
            log.debug("Redis cache put degraded for key={}: {}", key, ex.getMessage());
        }
    }

    @Override
    public void evict(String key) {
        if (!properties.isRedisEnabled() || key == null || key.isBlank()) {
            return;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            template.delete(key);
            recordMetric("eviction", categoryFromKey(key));
            lastKnownHealthy.set(true);
        } catch (Exception ex) {
            lastKnownHealthy.set(false);
            recordMetric("eviction_error", categoryFromKey(key));
            log.debug("Redis cache evict failed for key={}: {}", key, ex.getMessage());
        }
    }

    @Override
    public void evictByPattern(String keyPattern) {
        if (!properties.isRedisEnabled() || keyPattern == null || keyPattern.isBlank()) {
            return;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            Set<String> matched = template.execute((RedisConnection connection) -> {
                Set<String> keys = new HashSet<>();
                ScanOptions options = ScanOptions.scanOptions().match(keyPattern).count(250).build();
                try (Cursor<byte[]> cursor = connection.keyCommands().scan(options)) {
                    while (cursor.hasNext()) {
                        keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
                    }
                }
                return keys;
            });
            if (matched != null && !matched.isEmpty()) {
                template.delete(matched);
                recordMetric("eviction", "pattern");
            }
            lastKnownHealthy.set(true);
        } catch (Exception ex) {
            lastKnownHealthy.set(false);
            recordMetric("eviction_error", "pattern");
            log.debug("Redis cache pattern eviction failed for pattern={}: {}", keyPattern, ex.getMessage());
        }
    }

    @Override
    public boolean isHealthy() {
        if (!properties.isRedisEnabled()) {
            return true;
        }
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            return false;
        }
        try {
            String pong = template.execute((RedisConnection conn) -> conn.ping());
            boolean ok = "PONG".equalsIgnoreCase(pong);
            lastKnownHealthy.set(ok);
            return ok;
        } catch (Exception ex) {
            lastKnownHealthy.set(false);
            return false;
        }
    }

    public boolean getLastKnownHealthy() {
        return !properties.isRedisEnabled() || lastKnownHealthy.get();
    }

    private boolean isCacheActive() {
        return properties.isRedisEnabled() && properties.getCache().isEnabled();
    }

    private ReentrantLock acquireStripeLock(String key) {
        if (keyLocks.size() > MAX_LOCK_STRIPES) {
            keyLocks.clear();
        }
        return keyLocks.computeIfAbsent(key, k -> new ReentrantLock());
    }

    static Duration applyJitter(Duration base, double jitterRatio) {
        if (jitterRatio <= 0.0 || base.toMillis() < 20) {
            return base;
        }
        double boundedRatio = Math.min(0.45, Math.max(0.0, jitterRatio));
        double factor = 1.0 + ThreadLocalRandom.current().nextDouble(-boundedRatio, boundedRatio);
        long millis = Math.max(100L, Math.round(base.toMillis() * factor));
        return Duration.ofMillis(millis);
    }

    private String categoryFromKey(String key) {
        if (key == null) {
            return "unknown";
        }
        if (key.contains(":metadata")) {
            return "project_metadata";
        }
        if (key.contains(":service:")) {
            return "service_metadata";
        }
        if (key.contains(":dashboard:")) {
            return "dashboard_overview";
        }
        if (key.contains(":incident-statistics:")) {
            return "incident_statistics";
        }
        if (key.contains(":detection-rule:")) {
            return "detection_rule";
        }
        return "other";
    }

    private void recordMetric(String outcome, String category) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            registry.counter("incidentiq.cache.operations", "outcome", outcome, "category", category).increment();
        }
    }
}
