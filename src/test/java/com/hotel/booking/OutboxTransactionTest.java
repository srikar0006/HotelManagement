package com.hotel.booking;

import com.hotel.TestHotel;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.infrastructure.jdbc.JdbcDatabase;
import com.hotel.infrastructure.jdbc.OutboxRepository;
import com.hotel.notification.NoShowMarked;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Proves the outbox row and the booking row are written in ONE transaction: when the booking
 * update is rejected (optimistic locking), its event is rolled back too and never published.
 * Lives in com.hotel.booking because only this package may record events on a Booking.
 */
class OutboxTransactionTest {

    @Test
    void rejectedBookingSaveLeavesNoEventBehind() {
        JdbcDatabase db = JdbcDatabase.inMemory("outbox-" + UUID.randomUUID());
        TestHotel hotel = TestHotel.jdbc(db);
        OutboxRepository outbox = new OutboxRepository(db, TestData.CLOCK);
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(3, 1))
                .roomType(RoomType.DOUBLE).build());
        hotel.publishOutbox();

        Booking stale = hotel.bookings.findById(booking.id()).orElseThrow();
        hotel.bookingService.cancel(booking.id(), "guest called");  // the row moves to a newer version
        int waitingBefore = outbox.countUnpublished();

        stale.markNoShow(TestData.TODAY.plusDays(5));
        stale.record(new NoShowMarked(stale.id(), stale.guestId(), TestData.NOW));
        assertThrows(DomainException.class, () -> hotel.bookings.save(stale));

        assertEquals(waitingBefore, outbox.countUnpublished(), "the event was rolled back with the booking");
        hotel.publishOutbox();
        assertEquals(0, hotel.eventsOf(NoShowMarked.class).size(), "and so it is never published");
    }
}
