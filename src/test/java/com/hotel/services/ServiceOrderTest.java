package com.hotel.services;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.Guest;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests service orders: only while CHECKED_IN, quantity 1-20, charged to the folio. */
class ServiceOrderTest {

    private TestHotel hotel;
    private Booking booking;

    @BeforeEach
    void setUp() {
        hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(0, 2))
                .roomType(RoomType.DOUBLE).build());
    }

    @Test
    void cannotOrderBeforeCheckIn() {
        assertThrows(DomainException.class, () -> hotel.serviceOrders.order(booking.id(), ServiceType.SPA, 1));
    }

    @Test
    void orderWhileCheckedInIsAddedToTheBill() {
        hotel.bookingService.checkIn(booking.id());
        Money before = hotel.billing.folio(booking.id()).totalCharges();

        ServiceOrder order = hotel.serviceOrders.order(booking.id(), ServiceType.BREAKFAST, 2);

        assertEquals(Money.rupees(1_200), order.total());
        assertEquals(before.plus(Money.rupees(1_200)), hotel.billing.folio(booking.id()).totalCharges());
        assertEquals(1, hotel.serviceOrders.ordersFor(booking.id()).size());
    }

    @Test
    void cannotOrderAfterCheckOut() {
        hotel.bookingService.checkIn(booking.id());
        hotel.payBalance(booking);
        hotel.bookingService.checkOut(booking.id());
        assertThrows(DomainException.class, () -> hotel.serviceOrders.order(booking.id(), ServiceType.MINIBAR, 1));
    }

    @Test
    void invalidQuantitiesAreRejected() {
        assertThrows(DomainException.class,
                () -> new ServiceOrder("SO-1", BookingId.of("B"), ServiceType.SPA, 0, TestData.NOW));
        assertThrows(DomainException.class,
                () -> new ServiceOrder("SO-1", BookingId.of("B"), ServiceType.SPA, 21, TestData.NOW));
    }
}
