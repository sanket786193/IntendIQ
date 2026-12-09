package com.incidentiq.reliability.domain;

import java.time.Instant;
import java.util.Arrays;

/**
 * Thread-safe sliding-window Circuit Breaker state machine supporting
 * CLOSED -> OPEN -> HALF_OPEN -> CLOSED transitions with bounded half-open probe permits.
 */
public final class CircuitBreakerState {

    public enum State {
        CLOSED, OPEN, HALF_OPEN
    }

    private final CircuitBreakerPolicy policy;
    private final boolean[] windowResults;
    private int cursor = 0;
    private int recordedCount = 0;
    private State state = State.CLOSED;
    private Instant openedAt;
    private int halfOpenInFlight = 0;
    private int halfOpenSuccesses = 0;
    private int halfOpenFailures = 0;

    public CircuitBreakerState(CircuitBreakerPolicy policy) {
        this.policy = policy;
        this.windowResults = new boolean[policy.slidingWindowSize()];
    }

    public synchronized boolean allowCall(Instant now) {
        if (state == State.CLOSED) {
            return true;
        }
        if (state == State.OPEN) {
            if (openedAt != null && !now.isBefore(openedAt.plus(policy.openWaitDuration()))) {
                state = State.HALF_OPEN;
                halfOpenInFlight = 1;
                halfOpenSuccesses = 0;
                halfOpenFailures = 0;
                return true;
            }
            return false;
        }
        // HALF_OPEN: admit up to permittedHalfOpenCalls concurrent probes
        if (halfOpenInFlight + halfOpenSuccesses + halfOpenFailures < policy.permittedHalfOpenCalls()) {
            halfOpenInFlight++;
            return true;
        }
        return false;
    }

    public synchronized State recordSuccess() {
        if (state == State.HALF_OPEN) {
            halfOpenInFlight = Math.max(0, halfOpenInFlight - 1);
            halfOpenSuccesses++;
            if (halfOpenSuccesses >= policy.permittedHalfOpenCalls() && halfOpenFailures == 0) {
                transitionToClosed();
            }
            return state;
        }
        recordSample(true);
        return state;
    }

    public synchronized State recordFailure(Instant now) {
        if (state == State.HALF_OPEN) {
            halfOpenInFlight = Math.max(0, halfOpenInFlight - 1);
            halfOpenFailures++;
            transitionToOpen(now);
            return state;
        }
        recordSample(false);
        if (recordedCount >= policy.minimumNumberOfCalls()) {
            double failPct = failureRatePercent();
            if (failPct >= policy.failureRateThresholdPercent()) {
                transitionToOpen(now);
            }
        }
        return state;
    }

    private void recordSample(boolean success) {
        windowResults[cursor] = success;
        cursor = (cursor + 1) % windowResults.length;
        if (recordedCount < windowResults.length) {
            recordedCount++;
        }
    }

    private double failureRatePercent() {
        if (recordedCount == 0) {
            return 0.0;
        }
        int failures = 0;
        for (int i = 0; i < recordedCount; i++) {
            if (!windowResults[i]) {
                failures++;
            }
        }
        return (failures * 100.0) / recordedCount;
    }

    private void transitionToOpen(Instant now) {
        this.state = State.OPEN;
        this.openedAt = now;
        this.halfOpenInFlight = 0;
    }

    private void transitionToClosed() {
        this.state = State.CLOSED;
        this.openedAt = null;
        this.cursor = 0;
        this.recordedCount = 0;
        this.halfOpenInFlight = 0;
        this.halfOpenSuccesses = 0;
        this.halfOpenFailures = 0;
        Arrays.fill(windowResults, true);
    }

    public synchronized State getState() {
        return state;
    }
}
