package com.hotel.booking;

import com.hotel.MutableClock;
import com.hotel.TestHotel;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.Guest;
import com.hotel.infrastructure.email.ConsoleEmailSender;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.notification.BookingCancelled;
import com.hotel.notification.BookingConfirmed;
import com.hotel.notification.CheckedOut;
import com.hotel.notification.EmailNotifier;
import com.hotel.notification.NoShowMarked;
import com.hotel.notification.RoomReleased;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests modify(), markNoShow(), hold expiry and that each step publishes the right events. */
class BookingLifecycleEventsTest {

    private BookingRequest doubleRoom(Guest guest, int daysFromToday, int nights) {
        return BookingRequest.builder().guest(guest.id()).stay(TestData.stay(daysFromToday, nights))
                .roomType(RoomType.DOUBLE).build();
    }

    @Test
    void confirmAndCheckOutPublishEvents() {
        TestHotel hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = hotel.book(doubleRoom(guest, 0, 1));
        hotel.bookingService.checkIn(booking.id());
        hotel.payBalance(booking);
        hotel.bookingService.checkOut(booking.id());

        assertEquals(1, hotel.eventsOf(BookingConfirmed.class).size());
        assertEquals(1, hotel.eventsOf(CheckedOut.class).size());
    }

    @Test
    void emailIsSentOnConfirmation() {
        TestHotel hotel = new TestHotel();
        ByteArrayOutputStream printed = new ByteArrayOutputStream();
        hotel.events.subscribe(new EmailNotifier(
                new ConsoleEmailSender(new PrintStream(printed, true, StandardCharsets.UTF_8)), hotel.guests));
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");

        hotel.book(doubleRoom(guest, 3, 1));

        String output = printed.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("[EMAIL to g1@example.com]"), output);
        assertTrue(output.contains("confirmed"));
    }

    @Test
    void modifyMovesDatesAndReprices() {
        TestHotel hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = hotel.book(doubleRoom(guest, 3, 1)); // Wednesday 13th

        hotel.bookingService.modify(booking.id(), TestData.stay(3, 3)); // Wed-Fri, Friday is +20%

        assertEquals(TestData.stay(3, 3), booking.stay());
        // 4,000 + 4,000 + 4,800 = 12,800; each night <= 7,500 so 12% GST = 1,536
        assertEquals(Money.rupees(12_800), booking.roomCharge());
        assertEquals(Money.rupees(14_336), hotel.billing.folio(booking.id()).totalCharges());
    }

    @Test
    void modifyCannotMoveOntoAnotherGuestsNights() {
        TestHotel hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest asha = hotel.addGuest("G1");
        Guest ravi = hotel.addGuest("G2");
        Booking ashas = hotel.book(doubleRoom(asha, 3, 1));
        hotel.book(doubleRoom(ravi, 5, 1));

        assertThrows(DomainException.class, () -> hotel.bookingService.modify(ashas.id(), TestData.stay(3, 3)));
        assertEquals(TestData.stay(3, 1), ashas.stay(), "unchanged after failure");
    }

    @Test
    void noShowAfterCheckInDayKeepsDepositAndReleasesRoom() {
        MutableClock clock = new MutableClock(TestData.NOW, TestData.HOTEL_ZONE);
        TestHotel hotel = new TestHotel(clock, FakePaymentGateway.reliable());
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        Booking booking = hotel.book(doubleRoom(guest, 0, 2));
        Money deposit = hotel.billing.amountPaid(booking.id());

        clock.advance(Duration.ofDays(1));
        assertEquals(1, hotel.bookingService.markAllNoShows());

        assertEquals(BookingStatus.NO_SHOW, booking.status());
        assertEquals(deposit, hotel.billing.amountPaid(booking.id()), "deposit is kept");
        assertEquals(1, hotel.eventsOf(NoShowMarked.class).size());
        assertEquals(1, hotel.eventsOf(RoomReleased.class).size());
    }

    @Test
    void expiredHoldIsCancelled() {
        MutableClock clock = new MutableClock(TestData.NOW, TestData.HOTEL_ZONE);
        TestHotel hotel = new TestHotel(clock, FakePaymentGateway.reliable());
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        // A PENDING booking left behind (e.g. the app crashed while taking the deposit).
        Booking stuck = TestData.pendingBooking(hotel.rooms.findAll().get(0), TestData.stay(3, 1));
        hotel.bookings.save(stuck);

        clock.advance(Duration.ofMinutes(9));
        assertEquals(0, hotel.bookingService.expireHolds());
        clock.advance(Duration.ofMinutes(1));
        assertEquals(1, hotel.bookingService.expireHolds());

        assertEquals(BookingStatus.CANCELLED, stuck.status());
        assertEquals(1, hotel.eventsOf(BookingCancelled.class).size());
        assertTrue(guest.canBook());
    }
}
