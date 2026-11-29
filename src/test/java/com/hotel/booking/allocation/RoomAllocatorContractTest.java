package com.hotel.booking.allocation;

import com.hotel.booking.Booking;
import com.hotel.booking.TestData;
import com.hotel.common.DateRange;
import com.hotel.room.Amenity;
import com.hotel.room.MaintenanceBlock;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the RoomAllocator contract (see its Javadoc). Every allocator gets a subclass of this test,
 * so every allocator is held to exactly the same promises (Liskov Substitution Principle).
 */
public abstract class RoomAllocatorContractTest {

    /** Each subclass returns the allocator it wants tested. */
    protected abstract RoomAllocator allocator();

    protected final DateRange stay = TestData.stay(5, 3);
    protected final Room double101 = TestData.room(101, RoomType.DOUBLE);
    protected final Room double102 = TestData.room(102, RoomType.DOUBLE);
    protected final Room single201 = TestData.room(201, RoomType.SINGLE);
    protected final Room suite301 = TestData.room(301, RoomType.SUITE);
    protected final List<Room> allRooms = List.of(double101, double102, single201, suite301);

    private Optional<Room> allocate(RoomSearchCriteria criteria, List<Booking> activeBookings) {
        // List.of(...) lists are unmodifiable: an allocator that changes them crashes (postcondition 5).
        return allocator().allocate(criteria, allRooms, List.copyOf(activeBookings));
    }

    /** Asserts every postcondition for a room the allocator returned. */
    private void assertContractHolds(Room room, RoomSearchCriteria criteria, List<Booking> activeBookings) {
        assertTrue(allRooms.contains(room), "1: room must come from the list");
        assertTrue(RoomAllocator.isSuitable(room, criteria.withRoomType(room.type())), "2: room must be suitable");
        assertTrue(RoomAllocator.isFree(room, criteria.stay(), activeBookings), "3: room must be free");
        if (criteria.roomType() != null) {
            if (allocator().offersUpgrades()) {
                assertTrue(room.type().ordinal() >= criteria.roomType().ordinal(), "4: type same or higher");
            } else {
                assertTrue(room.type() == criteria.roomType(), "4: type must be the requested one");
            }
        }
    }

    @Test
    void returnsAFreeSuitableRoom() {
        RoomSearchCriteria criteria = RoomSearchCriteria.ofType(stay, 2, RoomType.DOUBLE);
        Room room = allocate(criteria, List.of()).orElseThrow();
        assertContractHolds(room, criteria, List.of());
    }

    @Test
    void neverReturnsARoomWithAnOverlappingBooking() {
        Booking existing = TestData.confirmedBooking(double101, TestData.stay(6, 2)); // overlaps "stay"
        List<Booking> active = List.of(existing);
        RoomSearchCriteria criteria = RoomSearchCriteria.ofType(stay, 2, RoomType.DOUBLE);

        Room room = allocate(criteria, active).orElseThrow();

        assertNotEquals(double101, room);
        assertContractHolds(room, criteria, active);
    }

    @Test
    void ignoresCancelledBookings() {
        Booking cancelled = TestData.pendingBooking(double101, stay);
        cancelled.cancel("test");
        RoomSearchCriteria criteria = new RoomSearchCriteria(stay, 2, RoomType.DOUBLE, Set.of(), false);

        Optional<Room> room = allocate(criteria, List.of(cancelled));

        assertTrue(room.isPresent());
        assertContractHolds(room.get(), criteria, List.of(cancelled));
    }

    @Test
    void backToBackBookingDoesNotBlockTheRoom() {
        DateRange endsWhenStayStarts = DateRange.of(stay.checkIn().minusDays(2), stay.checkIn());
        List<Booking> active = List.of(TestData.confirmedBooking(suite301, endsWhenStayStarts));
        RoomSearchCriteria criteria = RoomSearchCriteria.ofType(stay, 2, RoomType.SUITE);

        Optional<Room> room = allocate(criteria, active);

        assertTrue(room.isPresent());
        assertContractHolds(room.get(), criteria, active);
    }

    @Test
    void returnsEmptyWhenEverySuitableRoomIsTaken() {
        // Only one SUITE exists and it is booked; nothing is higher than SUITE, so even upgraders must say no.
        List<Booking> active = List.of(TestData.confirmedBooking(suite301, stay));
        assertFalse(allocate(RoomSearchCriteria.ofType(stay, 2, RoomType.SUITE), active).isPresent());
    }

    @Test
    void respectsCapacity() {
        RoomSearchCriteria fourGuests = RoomSearchCriteria.anyType(stay, 4);
        Room room = allocate(fourGuests, List.of()).orElseThrow();
        assertContractHolds(room, fourGuests, List.of());
    }

    @Test
    void respectsAmenities() {
        RoomSearchCriteria seaView = new RoomSearchCriteria(stay, 1, null, Set.of(Amenity.SEA_VIEW), false);
        assertFalse(allocate(seaView, List.of()).isPresent(), "no test room has a sea view");
    }

    @Test
    void skipsRoomsUnderMaintenance() {
        suite301.startMaintenance();
        assertFalse(allocate(RoomSearchCriteria.ofType(stay, 2, RoomType.SUITE), List.of()).isPresent());
    }

    @Test
    void skipsRoomsWithPlannedMaintenance() {
        suite301.scheduleMaintenance(new MaintenanceBlock(stay, "new carpet"));
        assertFalse(allocate(RoomSearchCriteria.ofType(stay, 2, RoomType.SUITE), List.of()).isPresent());
    }
}
