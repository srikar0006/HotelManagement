package com.hotel.room;

import com.hotel.common.DomainException;

import java.util.UUID;

/**
 * The unique identity of a room. A typed ID stops us mixing it up with a guest or booking ID.
 */
public record RoomId(String value) {

    public RoomId {
        // Invariant: a room ID is never null or blank
        if (value == null || value.isBlank()) {
            throw new DomainException("Room ID cannot be blank");
        }
    }

    public static RoomId of(String value) {
        return new RoomId(value);
    }

    /** Creates a fresh random ID. */
    public static RoomId newId() {
        return new RoomId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
