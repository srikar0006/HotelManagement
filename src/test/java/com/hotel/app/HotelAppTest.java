package com.hotel.app;

import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentMethod;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.guest.GuestId;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Smoke test of the composition root: everything is wired, seeded, and works together. */
class HotelAppTest {

    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();
    private final HotelApp app = new HotelApp(false, TestData.CLOCK,
            new PrintStream(printed, true, StandardCharsets.UTF_8));

    @Test
    void seeds36RoomsOnFiveFloorsAndFiveGuests() {
        app.seedIfEmpty();
        assertEquals(36, app.rooms.findAll().size());
        assertEquals(5, app.rooms.findAll().stream().map(room -> room.floor()).distinct().count());
        assertEquals(6, app.rooms.findByType(RoomType.SUITE).size());
        assertEquals(5, app.guests.findAll().size());
        assertEquals(2, app.coupons.findAll().size());
    }

    @Test
    void seedingTwiceAddsNoDuplicates() {
        app.seedIfEmpty();
        app.seedIfEmpty();
        assertEquals(36, app.rooms.findAll().size());
    }

    @Test
    void bookingThroughTheWiredAppSendsNotifications() {
        app.seedIfEmpty();
        Booking booking = app.bookingService.book(BookingRequest.builder().guest(GuestId.of("G-1003"))
                .stay(TestData.stay(3, 2)).roomType(RoomType.SUITE).adults(2).build(),
                PaymentMethod.UPI, IdempotencyKey.random());

        assertEquals(BookingStatus.CONFIRMED, booking.status());
        String output = printed.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("[EMAIL to meera.iyer@example.com]"), output);
        assertTrue(output.contains("[SMS to +919900112233]"), output);
        assertTrue(app.audit.entries().stream().anyMatch(entry -> entry.action().equals("BookingConfirmed")));
    }

    @Test
    void seededBlacklistedGuestCannotBook() {
        app.seedIfEmpty();
        BookingRequest request = BookingRequest.builder().guest(GuestId.of("G-1005"))
                .stay(TestData.stay(3, 1)).roomType(RoomType.SINGLE).build();
        assertThrows(DomainException.class,
                () -> app.bookingService.book(request, PaymentMethod.CASH, IdempotencyKey.random()));
    }
}
