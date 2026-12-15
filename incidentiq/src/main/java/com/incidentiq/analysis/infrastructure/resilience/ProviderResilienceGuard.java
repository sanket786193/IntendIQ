package com.incidentiq.analysis.infrastructure.resilience;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.domain.exception.LlmProviderException;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import com.incidentiq.reliability.domain.CircuitBreakerState;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.slf4j.MDC;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Isolates external LLM calls using a per-provider Circuit Breaker (CLOSED / OPEN / HALF_OPEN),
 * a Semaphore Bulkhead capping concurrent provider calls, and bounded request timeouts.
 * Never holds database locks during provider invocation.
 */
@Component
public class ProviderResilienceGuard implements DisposableBean {

    private final AnalysisConfigPort config;
    private final Clock clock;
    private final Semaphore bulkhead;
    private final ExecutorService callExecutor;
    private CircuitBreakerPort circuitBreakerPort;

    public ProviderResilienceGuard(AnalysisConfigPort config, Clock clock) {
        this(config, clock, null);
    }

    @Autowired
    public ProviderResilienceGuard(
            AnalysisConfigPort config,
            Clock clock,
            @Autowired(required = false) CircuitBreakerPort circuitBreakerPort
    ) {
        this.config = config;
        this.clock = clock;
        this.circuitBreakerPort = circuitBreakerPort != null
                ? circuitBreakerPort
                : new com.incidentiq.reliability.infrastructure.circuitbreaker.UnifiedCircuitBreakerAdapter(clock, new EmptyObjectProvider<>());
        this.bulkhead = new Semaphore(Math.max(1, config.maxConcurrentJobs()), true);
        this.callExecutor = Executors.newFixedThreadPool(
                Math.max(1, config.maxConcurrentJobs()),
                r -> {
                    Thread t = new Thread(r, "incidentiq-llm-call");
                    t.setDaemon(true);
                    return t;
                }
        );
    }

    private String breakerName(LlmProvider provider) {
        return "llm:" + provider.name().toLowerCase();
    }

    private CircuitBreakerPolicy policyFor(LlmProvider provider) {
        return new CircuitBreakerPolicy(
                breakerName(provider),
                Math.max(4, config.circuitBreakerFailureThreshold() * 2),
                Math.max(2, config.circuitBreakerFailureThreshold()),
                50.0,
                config.circuitBreakerOpenDuration(),
                1);
    }

    public <T> T execute(LlmProvider provider, Duration timeout, Supplier<T> supplier) {
        String breaker = breakerName(provider);
        if (!circuitBreakerPort.allowCall(breaker, policyFor(provider))) {
            throw new LlmProviderException(
                    "CIRCUIT_BREAKER_OPEN",
                    "Circuit breaker is OPEN for provider " + provider,
                    true,
                    config.circuitBreakerOpenDuration(),
                    null
            );
        }

        boolean acquired = false;
        try {
            acquired = bulkhead.tryAcquire(2, TimeUnit.SECONDS);
            if (!acquired) {
                throw new LlmProviderException(
                        "BULKHEAD_FULL",
                        "Maximum concurrent LLM provider calls exceeded",
                        true,
                        Duration.ofSeconds(5),
                        null
                );
            }

            long timeoutMs = Math.max(250L, timeout.toMillis());
            Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
            CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
                Map<String, String> prev = MDC.getCopyOfContextMap();
                if (capturedMdc != null) {
                    MDC.setContextMap(capturedMdc);
                }
                try {
                    return supplier.get();
                } finally {
                    if (prev != null) {
                        MDC.setContextMap(prev);
                    } else {
                        MDC.clear();
                    }
                }
            }, callExecutor);
            T result = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            circuitBreakerPort.recordSuccess(breaker);
            return result;
        } catch (TimeoutException ex) {
            circuitBreakerPort.recordFailure(breaker, ex);
            throw new LlmProviderException(
                    "PROVIDER_TIMEOUT",
                    "LLM provider request timed out after " + timeout.toMillis() + "ms (outcome uncertain)",
                    true,
                    null,
                    ex
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new LlmProviderException("PROVIDER_INTERRUPTED", "LLM request interrupted", true, null, ex);
        } catch (LlmProviderException ex) {
            if (ex.isRetryable()) {
                circuitBreakerPort.recordFailure(breaker, ex);
            }
            throw ex;
        } catch (Exception ex) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            if (cause instanceof LlmProviderException lpe) {
                if (lpe.isRetryable()) {
                    circuitBreakerPort.recordFailure(breaker, lpe);
                }
                throw lpe;
            }
            LlmProviderException classified = classifyException(cause);
            if (classified.isRetryable()) {
                circuitBreakerPort.recordFailure(breaker, classified);
            }
            throw classified;
        } finally {
            if (acquired) {
                bulkhead.release();
            }
        }
    }

    public static LlmProviderException classifyException(Throwable cause) {
        String msg = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
        String lower = msg.toLowerCase();
        if (lower.contains("401") || lower.contains("403") || lower.contains("unauthorized")
                || lower.contains("invalid_api_key") || lower.contains("authentication")) {
            return new LlmProviderException("PROVIDER_AUTH_ERROR", "Provider authentication failed", false, null, cause);
        }
        if (lower.contains("404") || lower.contains("model_not_found") || lower.contains("unknown model")) {
            return new LlmProviderException("UNSUPPORTED_MODEL", "Configured model not found or unsupported", false, null, cause);
        }
        if (lower.contains("context_length") || lower.contains("maximum context length") || lower.contains("too many tokens")) {
            return new LlmProviderException("CONTEXT_LENGTH_EXCEEDED", "Prompt exceeded model context window", false, null, cause);
        }
        if (lower.contains("429") || lower.contains("rate limit")) {
            return new LlmProviderException("PROVIDER_RATE_LIMITED", "Provider rate limit exceeded", true, Duration.ofSeconds(15), cause);
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return new LlmProviderException("PROVIDER_TIMEOUT", "Provider request timed out", true, null, cause);
        }
        if (lower.contains("connect") || lower.contains("502") || lower.contains("503") || lower.contains("504")
                || lower.contains("unavailable")) {
            return new LlmProviderException("PROVIDER_UNAVAILABLE", "Provider temporarily unavailable", true, Duration.ofSeconds(10), cause);
        }
        return new LlmProviderException("PROVIDER_ERROR", "Provider invocation failed: " + msg, true, null, cause);
    }

    public String circuitStateOf(LlmProvider provider) {
        return circuitBreakerPort.currentState(breakerName(provider)).name();
    }

    public boolean isExecutorShutdown() {
        return callExecutor.isShutdown();
    }

    @Override
    public void destroy() {
        callExecutor.shutdownNow();
    }

    private static final class EmptyObjectProvider<T> implements org.springframework.beans.factory.ObjectProvider<T> {
        @Override public T getObject(Object... args) { throw new UnsupportedOperationException(); }
        @Override public T getIfAvailable() { return null; }
        @Override public T getIfUnique() { return null; }
        @Override public T getObject() { throw new UnsupportedOperationException(); }
    }
}
