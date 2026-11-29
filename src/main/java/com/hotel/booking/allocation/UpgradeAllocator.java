package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Decorator around another allocator: if the requested type is sold out, it tries the next
 * higher types (SINGLE -> DOUBLE -> SUITE) so the guest gets a free upgrade instead of "sold out".
 */
public final class UpgradeAllocator implements RoomAllocator {

    private final RoomAllocator inner;

    public UpgradeAllocator(RoomAllocator inner) {
        this.inner = Objects.requireNonNull(inner, "inner");
    }

    @Override
    public Optional<Room> allocate(RoomSearchCriteria criteria, List<Room> rooms, List<Booking> activeBookings) {
        Optional<Room> exact = inner.allocate(criteria, rooms, activeBookings);
        if (exact.isPresent() || criteria.roomType() == null) {
            return exact;
        }
        // Try each higher type in order (enum order is SINGLE, DOUBLE, SUITE).
        for (RoomType higher : RoomType.values()) {
            if (higher.ordinal() > criteria.roomType().ordinal()) {
                Optional<Room> upgrade = inner.allocate(criteria.withRoomType(higher), rooms, activeBookings);
                if (upgrade.isPresent()) {
                    return upgrade;
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean offersUpgrades() {
        return true;
    }
}
