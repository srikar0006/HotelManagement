package com.hotel.notification;

import com.hotel.booking.BookingId;
import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;
import com.hotel.room.RoomNumber;

import java.time.Instant;
import java.util.Objects;

/**
 * The deposit was paid and the booking is firm.
 */
public record BookingConfirmed(BookingId bookingId, GuestId guestId, RoomNumber roomNumber, DateRange stay,
                               Money total, Instant occurredAt) implements DomainEvent {

    public BookingConfirmed {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(guestId);
        Objects.requireNonNull(roomNumber);
        Objects.requireNonNull(stay);
        Objects.requireNonNull(total);
        Objects.requireNonNull(occurredAt);
    }
}
