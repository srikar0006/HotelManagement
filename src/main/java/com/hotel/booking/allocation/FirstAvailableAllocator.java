package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Picks the free, suitable room with the lowest room number (lowest floor first).
 */
public final class FirstAvailableAllocator implements RoomAllocator {

    @Override
    public Optional<Room> allocate(RoomSearchCriteria criteria, List<Room> rooms, List<Booking> activeBookings) {
        return rooms.stream()
                .filter(room -> RoomAllocator.isSuitableAndFree(room, criteria, activeBookings))
                .min(Comparator.comparingInt(room -> room.number().value()));
    }
}
