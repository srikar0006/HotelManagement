package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.common.DateRange;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomStatus;

import java.util.List;
import java.util.Optional;

/**
 * Strategy that picks ONE room for a booking request. Different hotels (or seasons) can plug in
 * different strategies: first free room, cheapest room, free upgrade, ...
 *
 * <h2>Contract</h2>
 * <b>Preconditions</b> (the caller promises):
 * <ul>
 *   <li>criteria, rooms and activeBookings are not null;</li>
 *   <li>activeBookings contains every ACTIVE booking (PENDING, CONFIRMED, CHECKED_IN) that overlaps
 *       criteria.stay(); it may contain more, which the allocator must ignore if inactive.</li>
 * </ul>
 * <b>Postconditions</b> (the allocator promises), if a room is returned:
 * <ol>
 *   <li>it is one of the given rooms;</li>
 *   <li>it is suitable: it passes criteria.matches() for its own type (capacity, amenities,
 *       extra bed, no planned maintenance) and its status is not MAINTENANCE;</li>
 *   <li>it is free: no active booking for that room overlaps criteria.stay();</li>
 *   <li>its type equals criteria.roomType() (if one was asked for), or - only when
 *       {@link #offersUpgrades()} is true - a HIGHER type;</li>
 *   <li>the input lists are not modified.</li>
 * </ol>
 * If Optional.empty() is returned, then no room in the list meets postconditions 1-4.
 */
public interface RoomAllocator {

    Optional<Room> allocate(RoomSearchCriteria criteria, List<Room> rooms, List<Booking> activeBookings);

    /** True if this allocator may hand out a better room type than the one asked for. */
    default boolean offersUpgrades() {
        return false;
    }

    // ---- helpers shared by all allocators ------------------------------------------

    /** Postcondition 2: right type, size and amenities, and not out of service. */
    static boolean isSuitable(Room room, RoomSearchCriteria criteria) {
        return criteria.matches(room) && room.status() != RoomStatus.MAINTENANCE;
    }

    /** Postcondition 3: no active booking of this room overlaps the stay. */
    static boolean isFree(Room room, DateRange stay, List<Booking> activeBookings) {
        return activeBookings.stream().noneMatch(booking -> booking.blocks(room.id(), stay));
    }

    /** Both of the above. */
    static boolean isSuitableAndFree(Room room, RoomSearchCriteria criteria, List<Booking> activeBookings) {
        return isSuitable(room, criteria) && isFree(room, criteria.stay(), activeBookings);
    }
}
