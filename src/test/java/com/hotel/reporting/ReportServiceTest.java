package com.hotel.reporting;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.Guest;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests occupancy %, revenue per room type, ADR and RevPAR. */
class ReportServiceTest {

    private TestHotel hotel;
    private ReportService reports;
    private Guest guest;

    @BeforeEach
    void setUp() {
        hotel = new TestHotel();
        hotel.addRoom(101, RoomType.SINGLE);
        hotel.addRoom(201, RoomType.DOUBLE);
        hotel.addRoom(301, RoomType.SUITE);
        hotel.addRoom(302, RoomType.SUITE);
        guest = hotel.addGuest("G1");
        reports = new ReportService(hotel.rooms, hotel.bookings);
    }

    private Booking book(RoomType type, int daysFromToday, int nights) {
        return hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(daysFromToday, nights))
                .roomType(type).build());
    }

    @Test
    void occupancyCountsSoldRoomNights() {
        // Week of Mon 18 - Mon 25 Jan: 4 rooms x 7 nights = 28 available.
        DateRange week = TestData.stay(8, 7);
        book(RoomType.DOUBLE, 8, 2);   // 2 nights (Mon, Tue)
        book(RoomType.SUITE, 9, 3);    // 3 nights (Tue-Thu)
        Booking cancelled = book(RoomType.SINGLE, 8, 7);
        hotel.bookingService.cancel(cancelled.id(), "x"); // does not count

        OccupancyReport report = reports.occupancy(week);

        assertEquals(28, report.roomNightsAvailable());
        assertEquals(5, report.roomNightsSold());
        assertEquals(18, report.occupancyPercent()); // 5/28 = 17.86% -> 18%
    }

    @Test
    void revenuePerTypeAdrAndRevPar() {
        DateRange week = TestData.stay(8, 7);
        book(RoomType.DOUBLE, 8, 2);   // Mon + Tue at ₹4,000 = ₹8,000
        book(RoomType.SUITE, 9, 3);    // Tue-Thu at ₹9,000 = ₹27,000

        RevenueReport report = reports.revenue(week);

        assertEquals(Money.rupees(8_000), report.revenueByType().get(RoomType.DOUBLE));
        assertEquals(Money.rupees(27_000), report.revenueByType().get(RoomType.SUITE));
        assertEquals(Money.ZERO, report.revenueByType().get(RoomType.SINGLE));
        assertEquals(Money.rupees(35_000), report.totalRevenue());
        assertEquals(Money.rupees(7_000), report.adr());               // 35,000 / 5 sold
        assertEquals(Money.ofPaise(125_000), report.revPar());         // 35,000 / 28 available = ₹1,250
    }

    @Test
    void onlyNightsInsideThePeriodCount() {
        book(RoomType.DOUBLE, 8, 4);                                   // Mon-Thu, ₹16,000
        RevenueReport firstTwoNights = reports.revenue(TestData.stay(8, 2));
        assertEquals(Money.rupees(8_000), firstTwoNights.totalRevenue());
        assertEquals(2, firstTwoNights.roomNightsSold());
    }

    @Test
    void impossibleOccupancyCannotBeCreated() {
        assertThrows(DomainException.class, () -> new OccupancyReport(TestData.stay(1, 1), 4, 5));
    }
}
