package com.hotel.booking;

import com.hotel.pricing.OccupancyRateProvider;
import com.hotel.room.RoomRepository;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Works out how full the hotel is on a night: rooms with an active booking / all rooms, as a whole %.
 * Implements the pricing port, so pricing can use it without knowing about bookings.
 */
public final class HotelOccupancy implements OccupancyRateProvider {

    private final RoomRepository rooms;
    private final BookingRepository bookings;

    public HotelOccupancy(RoomRepository rooms, BookingRepository bookings) {
        this.rooms = Objects.requireNonNull(rooms);
        this.bookings = Objects.requireNonNull(bookings);
    }

    @Override
    public int occupancyPercent(LocalDate night) {
        int totalRooms = rooms.findAll().size();
        if (totalRooms == 0) {
            return 0;
        }
        long bookedRooms = bookings.findAll().stream()
                .filter(Booking::isActive)
                .filter(booking -> booking.stay().containsNight(night))
                .map(Booking::roomId)
                .distinct()
                .count();
        return (int) (bookedRooms * 100 / totalRooms);
    }
}
