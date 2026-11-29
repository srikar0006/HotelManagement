package com.hotel.common;

import java.time.Duration;
import java.time.Instant;

/**
 * A period between two exact instants, e.g. a 10-minute room hold.
 * The start is included, the end is excluded.
 */
public record TimeWindow(Instant start, Instant end) {

    public TimeWindow {
        if (start == null || end == null) {
            throw new DomainException("Start and end of a time window are required");
        }
        // Invariant: a time window always ends after it starts
        if (!end.isAfter(start)) {
            throw new DomainException("Time window end " + end + " must be after start " + start);
        }
    }

    /** Creates a window that starts at the given instant and lasts the given duration. */
    public static TimeWindow startingAt(Instant start, Duration length) {
        return new TimeWindow(start, start.plus(length));
    }

    /** True if the instant is inside the window (start included, end excluded). */
    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }

    /** True once the instant has reached or passed the end of the window. */
    public boolean hasEndedBy(Instant instant) {
        return !instant.isBefore(end);
    }

    public Duration length() {
        return Duration.between(start, end);
    }
}
