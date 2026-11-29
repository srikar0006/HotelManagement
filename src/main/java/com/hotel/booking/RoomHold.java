package com.hotel.booking;

import com.hotel.common.DomainException;
import com.hotel.common.TimeWindow;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Keeps a room reserved for a short time while the guest pays the deposit.
 * A hold lasts 10 minutes and is released exactly once (on payment, cancellation or expiry).
 */
public final class RoomHold {

    public static final Duration LENGTH = Duration.ofMinutes(10);

    private final TimeWindow window;
    private boolean released;

    /** Re-creates a hold, e.g. when loading a booking from the database. */
    public RoomHold(TimeWindow window, boolean released) {
        this.window = Objects.requireNonNull(window, "window");
        this.released = released;
    }

    /** Starts a fresh 10-minute hold at the given instant. */
    public static RoomHold startAt(Instant now) {
        return new RoomHold(TimeWindow.startingAt(now, LENGTH), false);
    }

    /** Releases the hold. */
    public void release() {
        // Invariant: a hold is released exactly once
        if (released) {
            throw new DomainException("Room hold has already been released");
        }
        released = true;
    }

    /** True if the hold is still unreleased but its 10 minutes are over. */
    public boolean isExpiredAt(Instant now) {
        return !released && window.hasEndedBy(now);
    }

    public boolean isReleased() {
        return released;
    }

    public TimeWindow window() {
        return window;
    }

    public Instant expiresAt() {
        return window.end();
    }
}
