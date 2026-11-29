package com.hotel.booking;

import com.hotel.common.DomainException;

import java.util.UUID;

/**
 * The unique identity of a booking, e.g. "BK-1A2B3C4D". Typed so it cannot be mixed up with other IDs.
 */
public record BookingId(String value) {

    public BookingId {
        // Invariant: a booking ID is never null or blank
        if (value == null || value.isBlank()) {
            throw new DomainException("Booking ID cannot be blank");
        }
    }

    public static BookingId of(String value) {
        return new BookingId(value);
    }

    /** Creates a fresh, short, human-friendly ID. */
    public static BookingId newId() {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return new BookingId("BK-" + random);
    }

    @Override
    public String toString() {
        return value;
    }
}
