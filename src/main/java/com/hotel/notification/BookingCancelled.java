package com.hotel.notification;

import com.hotel.booking.BookingId;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;

import java.time.Instant;
import java.util.Objects;

/**
 * A booking was cancelled (by the guest, by staff, or because its hold expired).
 */
public record BookingCancelled(BookingId bookingId, GuestId guestId, String reason, Money refund,
                               Instant occurredAt) implements DomainEvent {

    public BookingCancelled {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(guestId);
        Objects.requireNonNull(reason);
        Objects.requireNonNull(refund);
        Objects.requireNonNull(occurredAt);
    }
}
