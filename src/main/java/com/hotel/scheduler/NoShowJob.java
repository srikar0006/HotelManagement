package com.hotel.scheduler;

import com.hotel.booking.BookingService;

import java.util.Objects;

/**
 * Regularly marks CONFIRMED bookings whose check-in day is over as NO_SHOW (deposit kept).
 */
public final class NoShowJob extends ScheduledJob {

    private final BookingService bookings;

    public NoShowJob(BookingService bookings) {
        this.bookings = Objects.requireNonNull(bookings);
    }

    @Override
    public int runOnce() {
        return bookings.markAllNoShows();
    }

    @Override
    public String name() {
        return "NoShowJob";
    }
}
