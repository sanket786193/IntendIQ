package com.incidentiq.reliability.infrastructure.circuitbreaker;

import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import com.incidentiq.reliability.domain.CircuitBreakerState;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified sliding-window Circuit Breaker registry emitting Micrometer state gauges and transition counters.
 */
@Component
public class UnifiedCircuitBreakerAdapter implements CircuitBreakerPort {

    private static final Logger log = LoggerFactory.getLogger(UnifiedCircuitBreakerAdapter.class);

    private final Clock clock;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final ConcurrentHashMap<String, CircuitBreakerState> breakers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CircuitBreakerState.State> previousStates = new ConcurrentHashMap<>();

    public UnifiedCircuitBreakerAdapter(Clock clock, ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.clock = clock;
        this.meterRegistryProvider = meterRegistryProvider;
    }

    @Override
    public boolean allowCall(String breakerName, CircuitBreakerPolicy policy) {
        CircuitBreakerState breaker = getOrCreate(breakerName, policy);
        CircuitBreakerState.State before = breaker.getState();
        boolean allowed = breaker.allowCall(Instant.now(clock));
        CircuitBreakerState.State after = breaker.getState();
        recordTransitionIfChanged(breakerName, before, after);
        if (!allowed) {
            MeterRegistry registry = meterRegistryProvider.getIfAvailable();
            if (registry != null) {
                registry.counter("incidentiq.circuitbreaker.not_permitted", "breaker", breakerName).increment();
            }
        }
        return allowed;
    }

    @Override
    public void recordSuccess(String breakerName) {
        CircuitBreakerState breaker = breakers.get(breakerName);
        if (breaker == null) {
            return;
        }
        CircuitBreakerState.State before = breaker.getState();
        CircuitBreakerState.State after = breaker.recordSuccess();
        recordTransitionIfChanged(breakerName, before, after);
    }

    @Override
    public void recordFailure(String breakerName, Throwable error) {
        CircuitBreakerState breaker = breakers.get(breakerName);
        if (breaker == null) {
            return;
        }
        CircuitBreakerState.State before = breaker.getState();
        CircuitBreakerState.State after = breaker.recordFailure(Instant.now(clock));
        recordTransitionIfChanged(breakerName, before, after);
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            registry.counter("incidentiq.circuitbreaker.failures", "breaker", breakerName).increment();
        }
    }

    @Override
    public CircuitBreakerState.State currentState(String breakerName) {
        CircuitBreakerState breaker = breakers.get(breakerName);
        return breaker == null ? CircuitBreakerState.State.CLOSED : breaker.getState();
    }

    @Override
    public Map<String, CircuitBreakerState.State> allStates() {
        Map<String, CircuitBreakerState.State> map = new LinkedHashMap<>();
        breakers.forEach((name, state) -> map.put(name, state.getState()));
        return Collections.unmodifiableMap(map);
    }

    private CircuitBreakerState getOrCreate(String breakerName, CircuitBreakerPolicy policy) {
        return breakers.computeIfAbsent(breakerName, name -> {
            CircuitBreakerState created = new CircuitBreakerState(policy);
            previousStates.put(name, CircuitBreakerState.State.CLOSED);
            MeterRegistry registry = meterRegistryProvider.getIfAvailable();
            if (registry != null) {
                Gauge.builder("incidentiq.circuitbreaker.state", created, s -> switch (s.getState()) {
                            case CLOSED -> 0.0;
                            case HALF_OPEN -> 1.0;
                            case OPEN -> 2.0;
                        })
                        .description("Circuit breaker state: 0=CLOSED, 1=HALF_OPEN, 2=OPEN")
                        .tag("breaker", name)
                        .register(registry);
            }
            return created;
        });
    }

    private void recordTransitionIfChanged(
            String breakerName,
            CircuitBreakerState.State before,
            CircuitBreakerState.State after
    ) {
        if (before != after) {
            previousStates.put(breakerName, after);
            log.warn("Circuit breaker transition breaker={} from={} to={}", breakerName, before, after);
            MeterRegistry registry = meterRegistryProvider.getIfAvailable();
            if (registry != null) {
                registry.counter(
                        "incidentiq.circuitbreaker.transitions",
                        "breaker", breakerName,
                        "from", before.name(),
                        "to", after.name()
                ).increment();
            }
        }
    }
}
