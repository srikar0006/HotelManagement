package com.hotel.billing;

import com.hotel.common.DomainException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Stops calling a failing service for a while, so we fail fast instead of piling up timeouts.
 * CLOSED (normal) -> after N failures in a row -> OPEN (reject calls) -> after cool-down ->
 * HALF_OPEN (let a trial call through) -> success: CLOSED, failure: OPEN again.
 */
public final class CircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final int failureThreshold;
    private final Duration coolDown;
    private final Clock clock;

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private Instant openedAt;

    public CircuitBreaker(int failureThreshold, Duration coolDown, Clock clock) {
        // Invariant: threshold is at least 1 and the cool-down is positive
        if (failureThreshold < 1) {
            throw new DomainException("Failure threshold must be at least 1, got " + failureThreshold);
        }
        if (coolDown == null || coolDown.isNegative() || coolDown.isZero()) {
            throw new DomainException("Cool-down must be a positive duration");
        }
        this.failureThreshold = failureThreshold;
        this.coolDown = coolDown;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** The current state. An OPEN breaker whose cool-down has passed becomes HALF_OPEN. */
    public synchronized State state() {
        if (state == State.OPEN && !clock.instant().isBefore(openedAt.plus(coolDown))) {
            state = State.HALF_OPEN;
        }
        return state;
    }

    /** True if a call may go through now. */
    public synchronized boolean allowRequest() {
        return state() != State.OPEN;
    }

    public synchronized void recordSuccess() {
        consecutiveFailures = 0;
        state = State.CLOSED;
    }

    public synchronized void recordFailure() {
        consecutiveFailures++;
        // A failed trial call in HALF_OPEN opens the breaker again straight away.
        if (state() == State.HALF_OPEN || consecutiveFailures >= failureThreshold) {
            state = State.OPEN;
            openedAt = clock.instant();
        }
    }
}
