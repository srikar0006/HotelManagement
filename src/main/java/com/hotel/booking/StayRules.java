package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Hotel rules about which stays may be booked: 1-30 nights, not in the past, at most 365 days ahead.
 * Uses an injected Clock so tests can pretend "today" is any day.
 */
public final class StayRules {

    public static final int MIN_NIGHTS = 1;
    public static final int MAX_NIGHTS = 30;
    public static final int MAX_DAYS_AHEAD = 365;

    private final Clock clock;

    public StayRules(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Throws DomainException if the stay breaks any rule. */
    public void check(DateRange stay) {
        LocalDate today = LocalDate.now(clock);
        int nights = stay.numberOfNights();

        // Invariant: a booked stay is between 1 and 30 nights
        if (nights < MIN_NIGHTS || nights > MAX_NIGHTS) {
            throw new DomainException("A stay must be " + MIN_NIGHTS + "-" + MAX_NIGHTS + " nights, got " + nights);
        }
        // Invariant: check-in is never in the past
        if (stay.checkIn().isBefore(today)) {
            throw new DomainException("Check-in " + DateRange.format(stay.checkIn()) + " is in the past (today is " + DateRange.format(today) + ")");
        }
        // Invariant: check-in is at most 365 days ahead
        long daysAhead = ChronoUnit.DAYS.between(today, stay.checkIn());
        if (daysAhead > MAX_DAYS_AHEAD) {
            throw new DomainException("Check-in can be at most " + MAX_DAYS_AHEAD + " days ahead, got " + daysAhead);
        }
    }
}
