package com.hotel.booking;

import com.hotel.common.DateRange;
import com.hotel.guest.GuestId;

import java.util.List;
import java.util.Optional;

/**
 * Port for storing and finding bookings. Implementations live in com.hotel.infrastructure.
 */
public interface BookingRepository {

    /**
     * Saves a new booking or updates an existing one, then calls booking.markPersisted().
     * Contract: a database implementation throws DomainException if someone else saved the
     * same booking in the meantime (optimistic locking on version).
     */
    void save(Booking booking);

    Optional<Booking> findById(BookingId id);

    List<Booking> findAll();

    List<Booking> findByGuest(GuestId guestId);

    List<Booking> findByStatus(BookingStatus status);

    /** All active (PENDING, CONFIRMED, CHECKED_IN) bookings sharing at least one night with the stay. */
    default List<Booking> findActiveOverlapping(DateRange stay) {
        return findAll().stream()
                .filter(Booking::isActive)
                .filter(booking -> booking.stay().overlaps(stay))
                .toList();
    }
}
