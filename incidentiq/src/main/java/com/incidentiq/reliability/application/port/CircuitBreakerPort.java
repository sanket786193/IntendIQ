package com.incidentiq.reliability.application.port;

import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import com.incidentiq.reliability.domain.CircuitBreakerState;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Unified port for outbound dependency circuit breakers (LLM, embeddings, notifications).
 */
public interface CircuitBreakerPort {

    boolean allowCall(String breakerName, CircuitBreakerPolicy policy);

    void recordSuccess(String breakerName);

    void recordFailure(String breakerName, Throwable error);

    CircuitBreakerState.State currentState(String breakerName);

    Map<String, CircuitBreakerState.State> allStates();

    default <T> T execute(
            String breakerName,
            CircuitBreakerPolicy policy,
            Supplier<T> supplier,
            Supplier<T> fallback
    ) {
        if (!allowCall(breakerName, policy)) {
            return fallback.get();
        }
        try {
            T result = supplier.get();
            recordSuccess(breakerName);
            return result;
        } catch (RuntimeException ex) {
            recordFailure(breakerName, ex);
            throw ex;
        }
    }
}
