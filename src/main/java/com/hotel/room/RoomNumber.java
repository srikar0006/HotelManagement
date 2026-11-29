package com.hotel.room;

import com.hotel.common.DomainException;

/**
 * The number on a room door, e.g. 204 = floor 2, room 04.
 * Uniqueness across the hotel is enforced by RoomRepository.
 */
public record RoomNumber(int value) {

    public RoomNumber {
        // Invariant: a room number has exactly 3 digits and its first digit (the floor) is 1-9
        if (value < 100 || value > 999) {
            throw new DomainException("Room number must have 3 digits with floor 1-9, got " + value);
        }
    }

    public static RoomNumber of(int value) {
        return new RoomNumber(value);
    }

    /** Parses text such as "204". Throws DomainException if it is not a valid room number. */
    public static RoomNumber parse(String text) {
        if (text == null || !text.matches("\\d{3}")) {
            throw new DomainException("Room number must be exactly 3 digits, got '" + text + "'");
        }
        return new RoomNumber(Integer.parseInt(text));
    }

    /** The floor is the first digit, e.g. 204 is on floor 2. */
    public int floor() {
        return value / 100;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
