package com.hotel.notification;

import com.hotel.booking.BookingId;
import com.hotel.guest.GuestId;
import com.hotel.room.RoomId;

import java.time.Instant;
import java.util.Objects;

/**
 * A guest left. Housekeeping listens for this to clean the room.
 */
public record CheckedOut(BookingId bookingId, GuestId guestId, RoomId roomId, Instant occurredAt)
        implements DomainEvent {

    public CheckedOut {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(guestId);
        Objects.requireNonNull(roomId);
        Objects.requireNonNull(occurredAt);
    }
}
