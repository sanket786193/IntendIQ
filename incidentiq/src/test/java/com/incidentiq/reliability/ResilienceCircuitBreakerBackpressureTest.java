package com.incidentiq.reliability;

import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.application.port.BackpressurePort.WorkClass;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import com.incidentiq.reliability.domain.CircuitBreakerState;
import com.incidentiq.reliability.domain.SloDefinitions;
import com.incidentiq.reliability.infrastructure.backpressure.BackpressureCoordinatorAdapter;
import com.incidentiq.reliability.infrastructure.circuitbreaker.UnifiedCircuitBreakerAdapter;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import com.incidentiq.reliability.infrastructure.shutdown.GracefulShutdownLifecycle;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ResilienceCircuitBreakerBackpressureTest {

    @Test
    void circuitBreakerTransitionsClosedToOpenToHalfOpenToClosed() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-07T00:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now.get(); }
        };
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        UnifiedCircuitBreakerAdapter adapter = new UnifiedCircuitBreakerAdapter(mutableClock, providerOf(registry));
        CircuitBreakerPolicy policy = new CircuitBreakerPolicy("llm:openai", 4, 4, 50.0, Duration.ofSeconds(30), 2);

        for (int i = 0; i < 4; i++) {
            assertThat(adapter.allowCall("llm:openai", policy)).isTrue();
            adapter.recordFailure("llm:openai", new RuntimeException("timeout"));
        }

        assertThat(adapter.currentState("llm:openai")).isEqualTo(CircuitBreakerState.State.OPEN);
        assertThat(adapter.allowCall("llm:openai", policy)).isFalse();

        // Advance past openWaitDuration -> HALF_OPEN with bounded 2 probes
        now.set(now.get().plusSeconds(31));
        assertThat(adapter.allowCall("llm:openai", policy)).isTrue();
        assertThat(adapter.currentState("llm:openai")).isEqualTo(CircuitBreakerState.State.HALF_OPEN);
        assertThat(adapter.allowCall("llm:openai", policy)).isTrue();
        // 3rd concurrent probe blocked cleanly
        assertThat(adapter.allowCall("llm:openai", policy)).isFalse();

        adapter.recordSuccess("llm:openai");
        adapter.recordSuccess("llm:openai");
        assertThat(adapter.currentState("llm:openai")).isEqualTo(CircuitBreakerState.State.CLOSED);
        assertThat(registry.counter("incidentiq.circuitbreaker.not_permitted", "breaker", "llm:openai").count())
                .isEqualTo(2.0);
    }

    @Test
    void backpressureShedsNonCriticalUnderElevatedAndProtectsCriticalReadsUnderCritical() {
        ReliabilityProperties props = new ReliabilityProperties();
        props.getBackpressure().setElevatedHeapUtilization(0.99);
        props.getBackpressure().setCriticalHeapUtilization(0.995);
        props.getBackpressure().setElevatedDbPoolUtilization(0.75);
        props.getBackpressure().setCriticalDbPoolUtilization(0.90);
        props.getBackpressure().setCriticalOutboxBacklog(10_000L);

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        BackpressureCoordinatorAdapter coordinator = new BackpressureCoordinatorAdapter(
                props, providerOf(null), providerOf(registry));

        AtomicLong backlog = new AtomicLong(0L);
        coordinator.registerBacklogSupplier("outbox", backlog::get);

        // Normal pressure -> everything admitted
        assertThat(coordinator.evaluateAndAdmit(WorkClass.AI_INVESTIGATION).admitted()).isTrue();
        assertThat(coordinator.evaluateAndAdmit(WorkClass.LOG_INGESTION).admitted()).isTrue();

        // Push composite pressure into ELEVATED (80% of 10k backlog)
        backlog.set(8_000L);
        BackpressurePort.Decision aiUnderElevated = coordinator.evaluateAndAdmit(WorkClass.AI_INVESTIGATION);
        BackpressurePort.Decision ingestUnderElevated = coordinator.evaluateAndAdmit(WorkClass.LOG_INGESTION);
        assertThat(aiUnderElevated.level()).isEqualTo(BackpressurePort.Level.ELEVATED);
        assertThat(aiUnderElevated.admitted()).isFalse();
        assertThat(ingestUnderElevated.admitted()).isTrue();

        // Push into CRITICAL (100% backlog) -> ingestion sheds cleanly, auth & dashboard remain protected
        backlog.set(10_000L);
        assertThat(coordinator.evaluateAndAdmit(WorkClass.LOG_INGESTION).admitted()).isFalse();
        assertThat(coordinator.evaluateAndAdmit(WorkClass.AUTH_SECURITY).admitted()).isTrue();
        assertThat(coordinator.evaluateAndAdmit(WorkClass.DASHBOARD_QUERY).admitted()).isTrue();

        // Hysteresis prevents flapping right below threshold
        backlog.set(7_000L);
        assertThat(coordinator.currentLevel()).isEqualTo(BackpressurePort.Level.CRITICAL);

        // Drop well below hysteresis recovery point -> returns to NORMAL
        backlog.set(1_000L);
        assertThat(coordinator.currentLevel()).isEqualTo(BackpressurePort.Level.NORMAL);
    }

    @Test
    void hysteresisCalculationAndGracefulShutdownWorkCleanly() {
        SloDefinitions.BackpressureLevel elevated = SloDefinitions.evaluateWithHysteresis(
                SloDefinitions.BackpressureLevel.ELEVATED, 65.0, 75.0, 90.0, 60.0);
        assertThat(elevated).isEqualTo(SloDefinitions.BackpressureLevel.ELEVATED);

        GracefulShutdownLifecycle lifecycle = new GracefulShutdownLifecycle(
                new ReliabilityProperties(), providerOf(null), providerOf(null));
        AtomicBoolean drained = new AtomicBoolean(false);
        lifecycle.registerDrainHook(() -> drained.set(true));
        lifecycle.start();
        assertThat(lifecycle.isRunning()).isTrue();
        lifecycle.stop();
        assertThat(lifecycle.isRunning()).isFalse();
        assertThat(drained).isTrue();
    }

    private static <T> ObjectProvider<T> providerOf(T instance) {
        return new ObjectProvider<>() {
            @Override public T getObject(Object... args) { return instance; }
            @Override public T getIfAvailable() { return instance; }
            @Override public T getIfUnique() { return instance; }
            @Override public T getObject() { return instance; }
        };
    }
}
