package com.hotel.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * A hotel stay from a check-in date to a check-out date.
 * The guest sleeps on every night from check-in up to (but not including) check-out.
 */
public record DateRange(LocalDate checkIn, LocalDate checkOut) {

    /** How dates are written in messages and on bills: day/month/year, e.g. 24/12/2026. */
    public static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** The hotel's standard check-in time. "Hours before check-in" rules count to this moment. */
    public static final LocalTime CHECK_IN_TIME = LocalTime.of(14, 0);

    public DateRange {
        if (checkIn == null || checkOut == null) {
            throw new DomainException("Check-in and check-out dates are required");
        }
        // Invariant: checkout is always after checkin (a stay has at least one night)
        if (!checkOut.isAfter(checkIn)) {
            throw new DomainException(
                    "Check-out " + format(checkOut) + " must be after check-in " + format(checkIn));
        }
    }

    public static DateRange of(LocalDate checkIn, LocalDate checkOut) {
        return new DateRange(checkIn, checkOut);
    }

    /** Writes a date for people to read: 24/12/2026. (APIs and databases keep ISO 2026-12-24.) */
    public static String format(LocalDate date) {
        return date.format(DISPLAY_FORMAT);
    }

    /** Number of nights, e.g. 1st to 3rd = 2 nights. */
    public int numberOfNights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    /** The date of each night slept, e.g. 1st to 3rd gives [1st, 2nd]. */
    public List<LocalDate> nights() {
        List<LocalDate> result = new ArrayList<>();
        for (LocalDate night = checkIn; night.isBefore(checkOut); night = night.plusDays(1)) {
            result.add(night);
        }
        return List.copyOf(result);
    }

    /**
     * True if the two stays share at least one night.
     * Back-to-back stays (one checks out the day the other checks in) do NOT overlap.
     */
    public boolean overlaps(DateRange other) {
        return checkIn.isBefore(other.checkOut) && other.checkIn.isBefore(checkOut);
    }

    /** The exact moment of check-in (check-in date at 14:00) in the hotel's time zone. */
    public Instant checkInMoment(ZoneId hotelZone) {
        return checkIn.atTime(CHECK_IN_TIME).atZone(hotelZone).toInstant();
    }

    /** True if the guest sleeps in the room on the given night. */
    public boolean containsNight(LocalDate night) {
        return !night.isBefore(checkIn) && night.isBefore(checkOut);
    }

    @Override
    public String toString() {
        return format(checkIn) + " to " + format(checkOut) + " (" + numberOfNights() + " nights)";
    }
}
