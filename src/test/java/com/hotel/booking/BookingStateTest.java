package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.Room;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Set;

import static com.hotel.booking.BookingStatus.CANCELLED;
import static com.hotel.booking.BookingStatus.CHECKED_IN;
import static com.hotel.booking.BookingStatus.CHECKED_OUT;
import static com.hotel.booking.BookingStatus.CONFIRMED;
import static com.hotel.booking.BookingStatus.NO_SHOW;
import static com.hotel.booking.BookingStatus.PENDING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the booking state machine, both on the enum and on the Booking entity. */
class BookingStateTest {

    private final Room room = TestData.room(101, RoomType.DOUBLE);
    // Stay starts today, so check-in is allowed right now.
    private final DateRange stayFromToday = TestData.stay(0, 2);

    @Test
    void allowedTransitionsMatchTheDiagram() {
        assertEquals(Set.of(CONFIRMED, CANCELLED), PENDING.allowedNext());
        assertEquals(Set.of(CHECKED_IN, CANCELLED, NO_SHOW), CONFIRMED.allowedNext());
        assertEquals(Set.of(CHECKED_OUT), CHECKED_IN.allowedNext());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"CHECKED_OUT", "CANCELLED", "NO_SHOW"})
    void nothingLeavesAFinalState(BookingStatus finalState) {
        assertTrue(finalState.isFinal());
        for (BookingStatus next : BookingStatus.values()) {
            assertFalse(finalState.canMoveTo(next));
        }
    }

    @Test
    void onlyPendingConfirmedAndCheckedInAreActive() {
        assertTrue(PENDING.isActive());
        assertTrue(CONFIRMED.isActive());
        assertTrue(CHECKED_IN.isActive());
        assertFalse(CHECKED_OUT.isActive());
        assertFalse(CANCELLED.isActive());
        assertFalse(NO_SHOW.isActive());
    }

    @Test
    void happyPath() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        assertEquals(PENDING, booking.status());
        booking.confirm();
        assertTrue(booking.hold().isReleased());
        booking.checkIn(TestData.TODAY);
        booking.checkOut();
        assertEquals(CHECKED_OUT, booking.status());
    }

    @Test
    void pendingBookingCannotCheckIn() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        DomainException e = assertThrows(DomainException.class, () -> booking.checkIn(TestData.TODAY));
        assertTrue(e.getMessage().contains("PENDING to CHECKED_IN"));
    }

    @Test
    void cannotCheckInBeforeStayStarts() {
        Booking booking = TestData.confirmedBooking(room, TestData.stay(5, 2));
        assertThrows(DomainException.class, () -> booking.checkIn(TestData.TODAY));
        assertEquals(CONFIRMED, booking.status());
    }

    @Test
    void checkedInBookingCannotBeCancelled() {
        Booking booking = TestData.confirmedBooking(room, stayFromToday);
        booking.checkIn(TestData.TODAY);
        assertThrows(DomainException.class, () -> booking.cancel("changed mind"));
    }

    @Test
    void cancelledBookingCannotBeConfirmed() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        booking.cancel("changed mind");
        assertThrows(DomainException.class, booking::confirm);
        assertEquals("changed mind", booking.cancellationReason());
    }

    @Test
    void cancelNeedsReason() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        assertThrows(DomainException.class, () -> booking.cancel(" "));
        assertEquals(PENDING, booking.status());
    }

    @Test
    void noShowOnlyAfterCheckInDayIsOver() {
        Booking booking = TestData.confirmedBooking(room, stayFromToday);
        assertThrows(DomainException.class, () -> booking.markNoShow(TestData.TODAY));
        booking.markNoShow(TestData.TODAY.plusDays(1));
        assertEquals(NO_SHOW, booking.status());
    }

    @Test
    void pendingBookingCannotBeNoShow() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        assertThrows(DomainException.class, () -> booking.markNoShow(TestData.TODAY.plusDays(1)));
    }

    @Test
    void holdExpiresAfterTenMinutes() {
        Booking booking = TestData.pendingBooking(room, stayFromToday);
        assertFalse(booking.expireHoldIfDue(TestData.NOW.plusSeconds(599)));
        assertTrue(booking.expireHoldIfDue(TestData.NOW.plusSeconds(600)));
        assertEquals(CANCELLED, booking.status());
    }

    @Test
    void confirmedBookingDoesNotExpire() {
        Booking booking = TestData.confirmedBooking(room, stayFromToday);
        assertFalse(booking.expireHoldIfDue(TestData.NOW.plusSeconds(3600)));
        assertEquals(CONFIRMED, booking.status());
    }

    @Test
    void holdIsReleasedExactlyOnce() {
        RoomHold hold = RoomHold.startAt(TestData.NOW);
        hold.release();
        assertThrows(DomainException.class, hold::release);
    }

    @Test
    void inconsistentBookingCannotBeRestored() {
        // A CONFIRMED booking whose hold was never released is an illegal object.
        RoomHold openHold = RoomHold.startAt(TestData.NOW);
        assertThrows(DomainException.class, () -> Booking.restore(BookingId.of("B1"), TestData.guest("G1").id(),
                BookedRoom.of(room, Occupancy.adults(1)), stayFromToday, RatePlan.FLEXIBLE, Money.rupees(1),
                Money.ZERO, CONFIRMED, openHold, TestData.NOW, null, 0));
    }

    @Test
    void checkedOutBookingCannotBeModified() {
        Booking booking = TestData.confirmedBooking(room, stayFromToday);
        booking.checkIn(TestData.TODAY);
        booking.checkOut();
        assertThrows(DomainException.class, () -> booking.modify(booking.room(), TestData.stay(3, 1),
                Money.rupees(1), Money.ZERO));
    }
}
