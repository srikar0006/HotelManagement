package com.hotel.booking;

import java.util.Set;

/**
 * The life cycle of a booking as a state machine.
 * PENDING -> CONFIRMED -> CHECKED_IN -> CHECKED_OUT; PENDING/CONFIRMED -> CANCELLED; CONFIRMED -> NO_SHOW.
 */
public enum BookingStatus {

    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELLED,
    NO_SHOW;

    /** The states this state is allowed to move to next. Final states allow nothing. */
    public Set<BookingStatus> allowedNext() {
        return switch (this) {
            case PENDING -> Set.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> Set.of(CHECKED_IN, CANCELLED, NO_SHOW);
            case CHECKED_IN -> Set.of(CHECKED_OUT);
            case CHECKED_OUT, CANCELLED, NO_SHOW -> Set.of();
        };
    }

    public boolean canMoveTo(BookingStatus next) {
        return allowedNext().contains(next);
    }

    /** Active bookings hold their room: no other active booking may overlap them. */
    public boolean isActive() {
        return this == PENDING || this == CONFIRMED || this == CHECKED_IN;
    }

    /** Nothing ever leaves a final state. */
    public boolean isFinal() {
        return allowedNext().isEmpty();
    }
}
