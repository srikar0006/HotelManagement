package com.hotel.notification;

import com.hotel.booking.BookingId;
import com.hotel.guest.GuestId;

import java.time.Instant;
import java.util.Objects;

/**
 * A confirmed guest never arrived. The deposit is kept.
 */
public record NoShowMarked(BookingId bookingId, GuestId guestId, Instant occurredAt) implements DomainEvent {

    public NoShowMarked {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(guestId);
        Objects.requireNonNull(occurredAt);
    }
}
