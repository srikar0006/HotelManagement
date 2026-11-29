package com.hotel.services;

import com.hotel.billing.BillingService;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingStatus;
import com.hotel.common.DomainException;
import com.hotel.common.NotFoundException;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Takes service orders for checked-in guests and puts their price on the guest's folio.
 */
public final class ServiceOrderService {

    private final BookingRepository bookings;
    private final BillingService billing;
    private final Clock clock;
    private final List<ServiceOrder> orders = new ArrayList<>();
    private final AtomicLong counter = new AtomicLong();

    public ServiceOrderService(BookingRepository bookings, BillingService billing, Clock clock) {
        this.bookings = Objects.requireNonNull(bookings);
        this.billing = Objects.requireNonNull(billing);
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized ServiceOrder order(BookingId bookingId, ServiceType type, int quantity) {
        Booking booking = bookings.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("No booking with id " + bookingId));
        // Invariant: services can only be ordered while the guest is CHECKED_IN
        if (booking.status() != BookingStatus.CHECKED_IN) {
            throw new DomainException("Services can only be ordered while checked in; booking " + bookingId
                    + " is " + booking.status());
        }
        ServiceOrder order = new ServiceOrder("SO-" + counter.incrementAndGet(), bookingId, type, quantity, clock.instant());
        billing.addServiceCharge(bookingId, order.description(), order.total());
        orders.add(order);
        return order;
    }

    public synchronized List<ServiceOrder> ordersFor(BookingId bookingId) {
        return orders.stream().filter(order -> order.bookingId().equals(bookingId)).toList();
    }
}
