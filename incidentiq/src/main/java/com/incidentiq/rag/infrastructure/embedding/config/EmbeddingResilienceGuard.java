package com.incidentiq.rag.infrastructure.embedding.config;

import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import java.time.Clock;
import java.time.Duration;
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
 * Protects external embedding calls using bounded concurrency bulkhead, per-provider circuit breaker,
 * strict timeout enforcement, and vector dimension/finiteness verification.
 */
@Component
public class EmbeddingResilienceGuard implements DisposableBean {

    private final Semaphore bulkhead;
    private final ExecutorService executor;
    private final Clock clock;
    private final CircuitBreakerPort circuitBreakerPort;

    public EmbeddingResilienceGuard(RagConfigPort config, Clock clock) {
        this(config, clock, null);
    }

    @Autowired
    public EmbeddingResilienceGuard(
            RagConfigPort config,
            Clock clock,
            @Autowired(required = false) CircuitBreakerPort circuitBreakerPort
    ) {
        this.clock = clock;
        this.circuitBreakerPort = circuitBreakerPort != null
                ? circuitBreakerPort
                : new com.incidentiq.reliability.infrastructure.circuitbreaker.UnifiedCircuitBreakerAdapter(clock, new EmptyObjectProvider<>());
        int permits = Math.max(1, config.embeddingMaxConcurrentRequests());
        this.bulkhead = new Semaphore(permits, true);
        this.executor = Executors.newFixedThreadPool(permits, r -> {
            Thread t = new Thread(r, "incidentiq-embedding-call");
            t.setDaemon(true);
            return t;
        });
    }

    private String breakerName(EmbeddingProviderType provider) {
        return "embedding:" + provider.name().toLowerCase();
    }

    private CircuitBreakerPolicy policyFor(EmbeddingProviderType provider) {
        return new CircuitBreakerPolicy(breakerName(provider), 10, 5, 50.0, Duration.ofSeconds(60), 1);
    }

    public <T> T execute(EmbeddingProviderType provider, Duration timeout, Supplier<T> action) {
        String breaker = breakerName(provider);
        if (!circuitBreakerPort.allowCall(breaker, policyFor(provider))) {
            throw new EmbeddingProviderException(
                    "EMBEDDING_CIRCUIT_OPEN",
                    "Circuit breaker open for embedding provider " + provider,
                    true, Duration.ofSeconds(15), null
            );
        }

        boolean acquired = false;
        try {
            acquired = bulkhead.tryAcquire(2, TimeUnit.SECONDS);
            if (!acquired) {
                throw new EmbeddingProviderException(
                        "EMBEDDING_BULKHEAD_FULL",
                        "Maximum concurrent embedding calls reached",
                        true, Duration.ofSeconds(5), null
                );
            }
            Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
            CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
                Map<String, String> prev = MDC.getCopyOfContextMap();
                if (capturedMdc != null) {
                    MDC.setContextMap(capturedMdc);
                }
                try {
                    return action.get();
                } finally {
                    if (prev != null) {
                        MDC.setContextMap(prev);
                    } else {
                        MDC.clear();
                    }
                }
            }, executor);
            T res = future.get(Math.max(250L, timeout.toMillis()), TimeUnit.MILLISECONDS);
            circuitBreakerPort.recordSuccess(breaker);
            return res;
        } catch (TimeoutException ex) {
            circuitBreakerPort.recordFailure(breaker, ex);
            throw new EmbeddingProviderException(
                    "EMBEDDING_TIMEOUT",
                    "Embedding request timed out after " + timeout.toMillis() + "ms",
                    true, null, ex
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmbeddingProviderException("EMBEDDING_INTERRUPTED", "Embedding request interrupted", true, null, ex);
        } catch (EmbeddingProviderException ex) {
            if (ex.isRetryable()) {
                circuitBreakerPort.recordFailure(breaker, ex);
            }
            throw ex;
        } catch (Exception ex) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            if (cause instanceof EmbeddingProviderException epe) {
                if (epe.isRetryable()) {
                    circuitBreakerPort.recordFailure(breaker, epe);
                }
                throw epe;
            }
            EmbeddingProviderException classified = classifyException(cause);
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

    public static void validateVector(float[] vector, int expectedDimensions) {
        if (vector == null || vector.length == 0) {
            throw new EmbeddingProviderException("EMPTY_EMBEDDING", "Provider returned empty vector", false, null, null);
        }
        if (vector.length != expectedDimensions) {
            throw new EmbeddingProviderException(
                    "DIMENSION_MISMATCH",
                    "Expected embedding dimension " + expectedDimensions + " but provider returned " + vector.length,
                    false, null, null
            );
        }
        double normSq = 0.0d;
        for (float v : vector) {
            if (!Float.isFinite(v)) {
                throw new EmbeddingProviderException("NON_FINITE_VECTOR", "Provider returned NaN/Infinity vector coordinate", false, null, null);
            }
            normSq += (double) v * (double) v;
        }
        if (normSq == 0.0d) {
            throw new EmbeddingProviderException("ZERO_NORM_VECTOR", "Provider returned zero-magnitude vector", false, null, null);
        }
    }

    public static EmbeddingProviderException classifyException(Throwable cause) {
        String msg = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
        String lower = msg.toLowerCase();
        if (lower.contains("401") || lower.contains("403") || lower.contains("invalid_api_key") || lower.contains("unauthorized")) {
            return new EmbeddingProviderException("EMBEDDING_AUTH_ERROR", "Embedding provider authentication failed", false, null, cause);
        }
        if (lower.contains("404") || lower.contains("model_not_found") || lower.contains("unknown model")) {
            return new EmbeddingProviderException("UNSUPPORTED_EMBEDDING_MODEL", "Configured embedding model not found", false, null, cause);
        }
        if (lower.contains("429") || lower.contains("rate limit")) {
            return new EmbeddingProviderException("EMBEDDING_RATE_LIMITED", "Embedding rate limit exceeded", true, Duration.ofSeconds(15), cause);
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return new EmbeddingProviderException("EMBEDDING_TIMEOUT", "Embedding request timed out", true, null, cause);
        }
        if (lower.contains("connect") || lower.contains("502") || lower.contains("503") || lower.contains("unavailable")) {
            return new EmbeddingProviderException("EMBEDDING_UNAVAILABLE", "Embedding provider temporarily unavailable", true, Duration.ofSeconds(10), cause);
        }
        return new EmbeddingProviderException("EMBEDDING_ERROR", "Embedding invocation failed: " + msg, true, null, cause);
    }

    public String circuitStateOf(EmbeddingProviderType provider) {
        return circuitBreakerPort.currentState(breakerName(provider)).name();
    }

    public boolean isExecutorShutdown() {
        return executor.isShutdown();
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }

    private static final class EmptyObjectProvider<T> implements org.springframework.beans.factory.ObjectProvider<T> {
        @Override public T getObject(Object... args) { throw new UnsupportedOperationException(); }
        @Override public T getIfAvailable() { return null; }
        @Override public T getIfUnique() { return null; }
        @Override public T getObject() { throw new UnsupportedOperationException(); }
    }
}
