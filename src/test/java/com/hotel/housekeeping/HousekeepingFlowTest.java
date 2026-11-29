package com.hotel.housekeeping;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.room.Room;
import com.hotel.room.RoomStatus;
import com.hotel.room.RoomType;
import com.hotel.staff.StaffId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the check-out -> DIRTY -> task -> CLEANING -> AVAILABLE flow, driven by the CheckedOut event. */
class HousekeepingFlowTest {

    private static final StaffId MEENA = StaffId.of("S-HK1");

    @Test
    void checkOutCreatesTaskAndCleaningMakesRoomAvailable() {
        TestHotel hotel = new TestHotel();
        Room room = hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(0, 1))
                .roomType(RoomType.DOUBLE).build());
        hotel.bookingService.checkIn(booking.id());
        hotel.payBalance(booking);

        hotel.bookingService.checkOut(booking.id());

        assertEquals(RoomStatus.DIRTY, room.status());
        assertEquals(1, hotel.housekeeping.openTasks().size(), "the CheckedOut event created a task");

        HousekeepingTask task = hotel.housekeeping.start(room.id(), MEENA);
        assertEquals(RoomStatus.CLEANING, room.status());
        assertEquals(MEENA, task.assignedTo().orElseThrow());

        hotel.housekeeping.complete(room.id());
        assertEquals(RoomStatus.AVAILABLE, room.status());
        assertTrue(hotel.housekeeping.openTasks().isEmpty());
    }

    @Test
    void taskCannotBeCompletedBeforeItStarts() {
        HousekeepingTask task = new HousekeepingTask(TestData.room(101, RoomType.SINGLE).id(),
                TestData.room(101, RoomType.SINGLE).number(), TestData.NOW);
        assertThrows(DomainException.class, task::complete);
        task.start(MEENA);
        assertThrows(DomainException.class, () -> task.start(MEENA));
    }

    @Test
    void onlyOneOpenTaskPerRoom() {
        TestHotel hotel = new TestHotel();
        Room room = hotel.addRoom(101, RoomType.DOUBLE);
        hotel.housekeeping.createTask(room.id());
        assertThrows(DomainException.class, () -> hotel.housekeeping.createTask(room.id()));
    }

    @Test
    void cleaningCannotStartOnAnAvailableRoom() {
        TestHotel hotel = new TestHotel();
        Room room = hotel.addRoom(101, RoomType.DOUBLE);
        hotel.housekeeping.createTask(room.id());
        assertThrows(DomainException.class, () -> hotel.housekeeping.start(room.id(), MEENA));
        assertEquals(RoomStatus.AVAILABLE, room.status());
    }
}
