package com.hotel.reporting;

import com.hotel.booking.Booking;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingStatus;
import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Builds occupancy and revenue reports with streams. A booking's room charge is spread evenly
 * over its nights, so a report for part of a stay only counts the nights inside the period.
 */
public final class ReportService {

    /** Bookings that really use (or used) the room. Cancelled and no-show bookings do not count. */
    private static final Set<BookingStatus> SOLD = Set.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN,
            BookingStatus.CHECKED_OUT);

    private final RoomRepository rooms;
    private final BookingRepository bookings;

    public ReportService(RoomRepository rooms, BookingRepository bookings) {
        this.rooms = Objects.requireNonNull(rooms);
        this.bookings = Objects.requireNonNull(bookings);
    }

    /** One sold room-night: which type, which night, and what it earned. */
    private record SoldNight(RoomType type, LocalDate night, Money revenue) {
    }

    public OccupancyReport occupancy(DateRange period) {
        int sold = (int) soldNights(period).count();
        return new OccupancyReport(period, availableRoomNights(period), sold);
    }

    public RevenueReport revenue(DateRange period) {
        List<SoldNight> nights = soldNights(period).toList();
        Map<RoomType, Money> byType = nights.stream()
                .collect(Collectors.groupingBy(SoldNight::type,
                        Collectors.reducing(Money.ZERO, SoldNight::revenue, Money::plus)));
        return new RevenueReport(period, byType, nights.size(), availableRoomNights(period));
    }

    /** Occupancy % for each night of the period, in date order, e.g. for a chart. */
    public Map<LocalDate, Integer> dailyOccupancy(DateRange period) {
        return period.nights().stream()
                .collect(Collectors.toMap(night -> night,
                        night -> occupancy(DateRange.of(night, night.plusDays(1))).occupancyPercent(),
                        (first, second) -> first, TreeMap::new));
    }

    private int availableRoomNights(DateRange period) {
        return rooms.findAll().size() * period.numberOfNights();
    }

    /** Every sold room-night inside the period, across all bookings. */
    private Stream<SoldNight> soldNights(DateRange period) {
        return bookings.findAll().stream()
                .filter(booking -> SOLD.contains(booking.status()))
                .filter(booking -> booking.stay().overlaps(period))
                .flatMap(this::nightsOf)
                .filter(night -> period.containsNight(night.night()));
    }

    /** Splits a booking's room charge exactly over its nights (allocate never loses a paisa). */
    private Stream<SoldNight> nightsOf(Booking booking) {
        List<LocalDate> dates = booking.stay().nights();
        List<Money> shares = booking.roomCharge().allocate(dates.size());
        RoomType type = booking.room().roomType();
        return IntStream.range(0, dates.size()).mapToObj(i -> new SoldNight(type, dates.get(i), shares.get(i)));
    }
}
