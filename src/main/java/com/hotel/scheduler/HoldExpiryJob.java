package com.hotel.scheduler;

import com.hotel.booking.BookingService;

import java.util.Objects;

/**
 * Every few seconds: cancels PENDING bookings whose 10-minute room hold has run out,
 * so abandoned payments do not block rooms.
 */
public final class HoldExpiryJob extends ScheduledJob {

    private final BookingService bookings;

    public HoldExpiryJob(BookingService bookings) {
        this.bookings = Objects.requireNonNull(bookings);
    }

    @Override
    public int runOnce() {
        return bookings.expireHolds();
    }

    @Override
    public String name() {
        return "HoldExpiryJob";
    }
}
