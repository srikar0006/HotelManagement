package com.hotel.infrastructure.jdbc;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.TestData;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.guest.LoyaltyTier;
import com.hotel.notification.BookingCancelled;
import com.hotel.notification.BookingConfirmed;
import com.hotel.room.MaintenanceBlock;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomStatus;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the H2 repositories: round trips, constraints, optimistic locking and the outbox. */
class JdbcRepositoryTest {

    private JdbcDatabase db;
    private TestHotel hotel;
    private OutboxRepository outbox;

    @BeforeEach
    void setUp() {
        db = JdbcDatabase.inMemory("test-" + UUID.randomUUID()); // a fresh database for every test
        hotel = TestHotel.jdbc(db);
        outbox = new OutboxRepository(db, TestData.CLOCK);
    }

    private Booking bookDouble(Guest guest, int daysFromToday, int nights) {
        return hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(daysFromToday, nights))
                .roomType(RoomType.DOUBLE).build());
    }

    @Test
    void roomRoundTripKeepsStatusAmenitiesAndMaintenance() {
        Room room = hotel.addRoom(204, RoomType.DOUBLE);
        room.scheduleMaintenance(new MaintenanceBlock(TestData.stay(10, 2), "new AC"));
        room.startMaintenance();
        hotel.rooms.save(room);

        Room loaded = hotel.rooms.findByNumber(RoomNumber.of(204)).orElseThrow();

        assertNotSame(room, loaded);
        assertEquals(room, loaded);
        assertEquals(RoomStatus.MAINTENANCE, loaded.status());
        assertEquals(room.amenities(), loaded.amenities());
        assertTrue(loaded.isBlockedDuring(TestData.stay(11, 1)));
    }

    @Test
    void duplicateRoomNumberIsRejectedByTheDatabase() {
        hotel.addRoom(101, RoomType.SINGLE);
        Room sameNumber = new Room(RoomId.of("OTHER"), RoomNumber.of(101), RoomType.SUITE, Set.of());
        assertThrows(DomainException.class, () -> hotel.rooms.save(sameNumber));
    }

    @Test
    void guestRoundTripKeepsTierAndBlacklist() {
        Guest guest = hotel.addGuest("G1");
        guest.upgradeTier(LoyaltyTier.GOLD);
        guest.blacklist("smoking in room");
        hotel.guests.save(guest);

        Guest loaded = hotel.guests.findById(guest.id()).orElseThrow();

        assertEquals(LoyaltyTier.GOLD, loaded.tier());
        assertEquals("smoking in room", loaded.blacklistReason());
        assertEquals(guest.idProof(), loaded.idProof());
    }

    @Test
    void fullStayWorksOnTheDatabase() {
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = bookDouble(guest, 0, 1);

        hotel.bookingService.checkIn(booking.id());
        hotel.payBalance(booking);
        hotel.bookingService.checkOut(booking.id());

        Booking loaded = hotel.bookings.findById(booking.id()).orElseThrow();
        assertEquals(BookingStatus.CHECKED_OUT, loaded.status());
        assertEquals(booking.total(), loaded.total());
        assertEquals(RoomStatus.DIRTY, hotel.rooms.findByNumber(RoomNumber.of(101)).orElseThrow().status());
    }

    @Test
    void secondStaleCopyCannotOverwriteTheFirst() {
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = bookDouble(guest, 3, 1);
        // Two receptionists open the same booking at the same time.
        Booking copyA = hotel.bookings.findById(booking.id()).orElseThrow();
        Booking copyB = hotel.bookings.findById(booking.id()).orElseThrow();

        copyA.cancel("guest called");
        hotel.bookings.save(copyA);

        copyB.cancel("duplicate request");
        DomainException e = assertThrows(DomainException.class, () -> hotel.bookings.save(copyB));
        assertTrue(e.getMessage().contains("changed by someone else"));
        assertEquals("guest called", hotel.bookings.findById(booking.id()).orElseThrow().cancellationReason());
    }

    @Test
    void eventsWaitInTheOutboxUntilPublished() {
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        bookDouble(guest, 3, 1);

        assertTrue(outbox.countUnpublished() > 0, "saved together with the booking");
        assertTrue(hotel.eventsOf(BookingConfirmed.class).isEmpty(), "not delivered yet");

        hotel.publishOutbox();

        assertEquals(1, hotel.eventsOf(BookingConfirmed.class).size());
        assertEquals(0, outbox.countUnpublished());
    }

    @Test
    void overlapQueryIgnoresBackToBackAndInactive() {
        hotel.addRoom(101, RoomType.DOUBLE);
        hotel.addRoom(102, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        bookDouble(guest, 3, 2);                          // nights 13, 14
        Booking cancelled = bookDouble(guest, 3, 2);       // room 102, same nights
        hotel.bookingService.cancel(cancelled.id(), "x");

        DateRange backToBack = TestData.stay(5, 1);        // night 15
        DateRange overlapping = TestData.stay(4, 1);       // night 14

        assertTrue(hotel.bookings.findActiveOverlapping(backToBack).isEmpty());
        List<Booking> found = hotel.bookings.findActiveOverlapping(overlapping);
        assertEquals(1, found.size());
        assertEquals(BookingStatus.CONFIRMED, found.get(0).status());
    }

    @Test
    void outboxEventsSurviveTheTextRoundTrip() {
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = bookDouble(guest, 3, 1);
        hotel.bookingService.cancel(booking.id(), "reason with = and\nnew line");

        hotel.publishOutbox();

        BookingCancelled cancelled = hotel.eventsOf(BookingCancelled.class).get(0);
        assertEquals("reason with = and\nnew line", cancelled.reason());
        assertEquals(booking.id(), cancelled.bookingId());
    }
}
