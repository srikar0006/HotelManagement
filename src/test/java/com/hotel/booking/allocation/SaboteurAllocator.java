package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;

import java.util.List;
import java.util.Optional;

/**
 * A deliberately BROKEN allocator: it ignores existing bookings, so it can hand out a room that
 * is already booked. It exists only to prove that the contract tests catch this bug.
 */
class SaboteurAllocator implements RoomAllocator {

    @Override
    public Optional<Room> allocate(RoomSearchCriteria criteria, List<Room> rooms, List<Booking> activeBookings) {
        // BUG on purpose: checks suitability but never calls isFree(...).
        return rooms.stream().filter(room -> RoomAllocator.isSuitable(room, criteria)).findFirst();
    }
}
