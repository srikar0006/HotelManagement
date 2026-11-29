package com.hotel.booking;

import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentMethod;
import com.hotel.common.DateRange;
import com.hotel.pricing.PriceQuote;
import com.hotel.room.Room;
import com.hotel.room.RoomSearchCriteria;

import java.util.List;

/**
 * Everything staff can do with bookings. BookingService does the work; SecuredBookingService is a
 * Proxy with the same interface that checks permissions first. Callers cannot tell them apart.
 */
public interface BookingOperations {

    /** Rooms that fit the search and are free for its dates. */
    List<Room> searchAvailable(RoomSearchCriteria criteria);

    PriceQuote quote(BookingRequest request);

    Booking book(BookingRequest request, PaymentMethod depositMethod, IdempotencyKey key);

    /** Moves a PENDING/CONFIRMED booking to new dates (same room if free, else another of the same type). */
    Booking modify(BookingId id, DateRange newStay);

    Booking cancel(BookingId id, String reason);

    Booking checkIn(BookingId id);

    Booking checkOut(BookingId id);

    Booking markNoShow(BookingId id);

    Booking find(BookingId id);

    List<Booking> findAll();
}
