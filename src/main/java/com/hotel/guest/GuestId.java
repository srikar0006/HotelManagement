package com.hotel.guest;

import com.hotel.common.DomainException;

import java.util.UUID;

/**
 * The unique identity of a guest. A typed ID stops us mixing it up with a room or booking ID.
 */
public record GuestId(String value) {

    public GuestId {
        // Invariant: a guest ID is never null or blank
        if (value == null || value.isBlank()) {
            throw new DomainException("Guest ID cannot be blank");
        }
    }

    public static GuestId of(String value) {
        return new GuestId(value);
    }

    /** Creates a fresh random ID. */
    public static GuestId newId() {
        return new GuestId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
