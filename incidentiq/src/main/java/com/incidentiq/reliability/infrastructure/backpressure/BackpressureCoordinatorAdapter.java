package com.incidentiq.reliability.infrastructure.backpressure;

import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.domain.SloDefinitions;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/**
 * Evaluates system pressure across HikariCP DB connections, outbox backlog, worker queues,
 * and JVM heap with hysteresis to shed non-critical traffic cleanly before cascading failure.
 */
@Component
public class BackpressureCoordinatorAdapter implements BackpressurePort {

    private final ReliabilityProperties properties;
    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final Map<String, LongSupplier> backlogSuppliers = new ConcurrentHashMap<>();
    private final Map<String, DoubleSupplierGauge> queueUtilizationSuppliers = new ConcurrentHashMap<>();
    private final AtomicReference<SloDefinitions.BackpressureLevel> internalLevel =
            new AtomicReference<>(SloDefinitions.BackpressureLevel.HEALTHY);
    private final AtomicInteger activeIngestionCounter = new AtomicInteger(0);

    @FunctionalInterface
    public interface DoubleSupplierGauge {
        double utilizationRatio();
    }

    public BackpressureCoordinatorAdapter(
            ReliabilityProperties properties,
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        this.properties = properties;
        this.dataSourceProvider = dataSourceProvider;
        this.meterRegistryProvider = meterRegistryProvider;
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            Gauge.builder("incidentiq.backpressure.level", this, adapter -> switch (adapter.currentLevel()) {
                        case NORMAL -> 0.0;
                        case ELEVATED -> 1.0;
                        case CRITICAL -> 2.0;
                    })
                    .description("Current backpressure level: 0=NORMAL, 1=ELEVATED, 2=CRITICAL")
                    .register(registry);
        }
    }

    public void registerBacklogSupplier(String name, LongSupplier supplier) {
        if (name != null && supplier != null) {
            backlogSuppliers.put(name, supplier);
        }
    }

    public void registerQueueUtilization(String name, DoubleSupplierGauge supplier) {
        if (name != null && supplier != null) {
            queueUtilizationSuppliers.put(name, supplier);
        }
    }

    public void incrementActiveIngestion() {
        activeIngestionCounter.incrementAndGet();
    }

    public void decrementActiveIngestion() {
        activeIngestionCounter.updateAndGet(v -> Math.max(0, v - 1));
    }

    @Override
    public Decision evaluateAndAdmit(WorkClass workClass) {
        ReliabilityProperties.Backpressure cfg = properties.getBackpressure();
        if (!cfg.isEnabled()) {
            return new Decision(true, Level.NORMAL, 0, "backpressure_disabled");
        }

        Snapshot snap = snapshot();
        Level level = snap.level();
        if (level == Level.NORMAL) {
            return new Decision(true, level, 0, "ok");
        }

        // Under ELEVATED: admit core operations (auth, ingestion, dashboard queries), shed heavy non-critical compute
        if (level == Level.ELEVATED) {
            return switch (workClass) {
                case RULE_SIMULATION, AI_INVESTIGATION -> shed(workClass, level, cfg.getRetryAfterElevatedSeconds(),
                        "System pressure elevated; deferring heavy simulation/AI requests");
                default -> new Decision(true, level, 0, "admitted_under_elevated");
            };
        }

        // Under CRITICAL: protect health/auth/critical incident reads while shedding heavy/high-burst endpoints cleanly
        return switch (workClass) {
            case AUTH_SECURITY, DASHBOARD_QUERY -> new Decision(true, level, 0, "critical_protected_class");
            case LOG_INGESTION -> {
                if (snap.dbPoolUtilization() >= cfg.getCriticalDbPoolUtilization()
                        || snap.outboxBacklog() >= cfg.getCriticalOutboxBacklog()) {
                    yield shed(workClass, level, cfg.getRetryAfterCriticalSeconds(),
                            "Critical DB pool/outbox saturation; retry ingestion shortly");
                }
                yield new Decision(true, level, 0, "ingestion_admitted");
            }
            default -> shed(workClass, level, cfg.getRetryAfterCriticalSeconds(),
                    "System in critical backpressure load-shedding mode");
        };
    }

    @Override
    public Level currentLevel() {
        return toPublicLevel(recomputeLevel(dbPoolUtilization(), outboxBacklog(), maxQueueUtilization(), heapUtilization()));
    }

    @Override
    public Snapshot snapshot() {
        double dbUtil = dbPoolUtilization();
        long backlog = outboxBacklog();
        double aiQueue = maxQueueUtilization();
        double heapUtil = heapUtilization();
        Level level = toPublicLevel(recomputeLevel(dbUtil, backlog, aiQueue, heapUtil));
        return new Snapshot(level, dbUtil, backlog, aiQueue, heapUtil, activeIngestionCounter.get());
    }

    private Decision shed(WorkClass workClass, Level level, int retryAfter, String reason) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            registry.counter(
                    "incidentiq.backpressure.shed",
                    "work_class", workClass.name().toLowerCase(),
                    "level", level.name().toLowerCase()
            ).increment();
        }
        return new Decision(false, level, retryAfter, reason);
    }

    private SloDefinitions.BackpressureLevel recomputeLevel(
            double dbUtil,
            long backlog,
            double queueUtil,
            double heapUtil
    ) {
        ReliabilityProperties.Backpressure cfg = properties.getBackpressure();
        double dbPct = dbUtil * 100.0;
        double heapPct = heapUtil * 100.0;
        double queuePct = queueUtil * 100.0;
        double backlogNormalized = cfg.getCriticalOutboxBacklog() > 0
                ? (backlog * 100.0) / cfg.getCriticalOutboxBacklog()
                : 0.0;

        double compositeSignal = Math.max(
                Math.max(dbPct, heapPct),
                Math.max(queuePct, backlogNormalized));

        double elevatedThreshold = Math.min(cfg.getElevatedDbPoolUtilization(), cfg.getElevatedHeapUtilization()) * 100.0;
        double criticalThreshold = Math.min(cfg.getCriticalDbPoolUtilization(), cfg.getCriticalHeapUtilization()) * 100.0;
        double recoverThreshold = elevatedThreshold * cfg.getRecoveryHysteresisFactor();

        SloDefinitions.BackpressureLevel updated = SloDefinitions.evaluateWithHysteresis(
                internalLevel.get(),
                compositeSignal,
                elevatedThreshold,
                criticalThreshold,
                recoverThreshold);
        internalLevel.set(updated);
        return updated;
    }

    private Level toPublicLevel(SloDefinitions.BackpressureLevel lvl) {
        return switch (lvl) {
            case HEALTHY -> Level.NORMAL;
            case ELEVATED -> Level.ELEVATED;
            case SHEDDING_NON_CRITICAL -> Level.CRITICAL;
        };
    }

    private double dbPoolUtilization() {
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds instanceof HikariDataSource hikari) {
            HikariPoolMXBean mxBean = hikari.getHikariPoolMXBean();
            int max = hikari.getMaximumPoolSize();
            if (mxBean != null && max > 0) {
                return Math.min(1.0, (double) mxBean.getActiveConnections() / max);
            }
        }
        return 0.0;
    }

    private long outboxBacklog() {
        long max = 0L;
        for (LongSupplier supplier : backlogSuppliers.values()) {
            try {
                max = Math.max(max, Math.max(0L, supplier.getAsLong()));
            } catch (Exception ignored) {
            }
        }
        return max;
    }

    private double maxQueueUtilization() {
        double max = 0.0;
        for (DoubleSupplierGauge supplier : queueUtilizationSuppliers.values()) {
            try {
                max = Math.max(max, Math.max(0.0, Math.min(1.0, supplier.utilizationRatio())));
            } catch (Exception ignored) {
            }
        }
        return max;
    }

    private double heapUtilization() {
        Runtime rt = Runtime.getRuntime();
        long maxMemory = rt.maxMemory();
        if (maxMemory <= 0 || maxMemory == Long.MAX_VALUE) {
            return 0.0;
        }
        long used = rt.totalMemory() - rt.freeMemory();
        return Math.min(1.0, (double) used / maxMemory);
    }
}
