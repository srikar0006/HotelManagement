package com.hotel.booking.waitlist;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.notification.WaitlistSlotOpened;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the waitlist: no duplicates, first come first served, triggered by RoomReleased. */
class WaitlistTest {

    private TestHotel hotel;
    private Guest asha;
    private Guest ravi;
    private Guest meera;
    private final DateRange stay = TestData.stay(5, 2);

    @BeforeEach
    void setUp() {
        hotel = new TestHotel();
        hotel.addRoom(301, RoomType.SUITE);
        asha = hotel.addGuest("G1");
        ravi = hotel.addGuest("G2");
        meera = hotel.addGuest("G3");
    }

    @Test
    void sameGuestCannotJoinTwiceForSameRequest() {
        hotel.waitlist.join(ravi.id(), RoomType.SUITE, stay);
        assertThrows(DomainException.class, () -> hotel.waitlist.join(ravi.id(), RoomType.SUITE, stay));
    }

    @Test
    void cancellationOffersTheSlotToTheFirstMatchingGuest() {
        Booking ashasSuite = hotel.book(BookingRequest.builder().guest(asha.id()).stay(stay)
                .roomType(RoomType.SUITE).build());
        hotel.waitlist.join(ravi.id(), RoomType.SUITE, stay);
        hotel.waitlist.join(meera.id(), RoomType.SUITE, stay);
        hotel.waitlist.join(meera.id(), RoomType.DOUBLE, stay); // wrong type, ignored

        hotel.bookingService.cancel(ashasSuite.id(), "flight cancelled");

        List<WaitlistSlotOpened> offers = hotel.eventsOf(WaitlistSlotOpened.class);
        assertEquals(1, offers.size());
        assertEquals(ravi.id(), offers.get(0).guestId(), "Ravi joined first");
        assertEquals(2, hotel.waitlist.entries().size(), "Ravi left the list, Meera's two entries remain");
    }

    @Test
    void releaseForOtherDatesOffersNothing() {
        Booking other = hotel.book(BookingRequest.builder().guest(asha.id()).stay(TestData.stay(20, 1))
                .roomType(RoomType.SUITE).build());
        hotel.waitlist.join(ravi.id(), RoomType.SUITE, stay);

        hotel.bookingService.cancel(other.id(), "no longer needed");

        assertTrue(hotel.eventsOf(WaitlistSlotOpened.class).isEmpty());
    }
}
