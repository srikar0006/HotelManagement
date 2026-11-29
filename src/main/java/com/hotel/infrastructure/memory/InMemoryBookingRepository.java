package com.hotel.infrastructure.memory;

import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingStatus;
import com.hotel.guest.GuestId;
import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventPublisher;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps bookings in a thread-safe map. On save it publishes the booking's recorded events
 * straight away (there is no database transaction to wait for). Data is lost when the program stops.
 */
public class InMemoryBookingRepository implements BookingRepository {

    private final Map<BookingId, Booking> bookings = new ConcurrentHashMap<>();
    private final EventPublisher publisher;

    public InMemoryBookingRepository(EventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher);
    }

    @Override
    public void save(Booking booking) {
        bookings.put(booking.id(), booking);
        booking.markPersisted();
        List<DomainEvent> events = booking.pullRecordedEvents();
        events.forEach(publisher::publish);
    }

    @Override
    public Optional<Booking> findById(BookingId id) {
        return Optional.ofNullable(bookings.get(id));
    }

    @Override
    public List<Booking> findAll() {
        return bookings.values().stream().sorted(Comparator.comparing(Booking::createdAt)).toList();
    }

    @Override
    public List<Booking> findByGuest(GuestId guestId) {
        return findAll().stream().filter(booking -> booking.guestId().equals(guestId)).toList();
    }

    @Override
    public List<Booking> findByStatus(BookingStatus status) {
        return findAll().stream().filter(booking -> booking.status() == status).toList();
    }
}
