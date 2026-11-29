package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.guest.Email;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.IdProof;
import com.hotel.guest.PhoneNumber;
import com.hotel.room.Amenity;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomType;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/** Shared helpers that build test objects, so each test only shows what matters to it. */
public final class TestData {

    public static final ZoneId HOTEL_ZONE = ZoneId.of("Asia/Kolkata");
    /** "Now" in every test: Sunday 10 January 2027, 10:00 in India. */
    public static final Instant NOW = Instant.parse("2027-01-10T04:30:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, HOTEL_ZONE);
    public static final LocalDate TODAY = LocalDate.of(2027, 1, 10);

    private TestData() {
    }

    public static Room room(int number, RoomType type) {
        return new Room(RoomId.of("R" + number), RoomNumber.of(number), type, Set.of(Amenity.WIFI));
    }

    public static Guest guest(String id) {
        return Guest.register(GuestId.of(id), "Guest " + id, Email.of(id.toLowerCase() + "@example.com"),
                PhoneNumber.of("9876543210"), LocalDate.of(1990, 1, 1),
                IdProof.of(IdProof.Type.AADHAAR, "123456789012"), CLOCK);
    }

    /** A stay starting the given number of days after TODAY. */
    public static DateRange stay(int daysFromToday, int nights) {
        LocalDate checkIn = TODAY.plusDays(daysFromToday);
        return DateRange.of(checkIn, checkIn.plusDays(nights));
    }

    /** A fresh PENDING booking of the room for the stay. */
    public static Booking pendingBooking(Room room, DateRange stay) {
        return Booking.create(BookingId.newId(), GuestId.of("G1"), BookedRoom.of(room, Occupancy.adults(1)),
                stay, RatePlan.FLEXIBLE, Money.rupees(1000), Money.ZERO, NOW);
    }

    /** A CONFIRMED booking of the room for the stay. */
    public static Booking confirmedBooking(Room room, DateRange stay) {
        Booking booking = pendingBooking(room, stay);
        booking.confirm();
        return booking;
    }
}
