package com.hotel.services;

import com.hotel.booking.BookingId;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.Instant;

/**
 * One order of an extra service, e.g. "2 x Breakfast buffet" for booking BK-1234.
 */
public record ServiceOrder(String id, BookingId bookingId, ServiceType type, int quantity, Instant orderedAt) {

    public static final int MAX_QUANTITY = 20;

    public ServiceOrder {
        if (id == null || id.isBlank() || bookingId == null || type == null || orderedAt == null) {
            throw new DomainException("A service order needs an id, booking, type and time");
        }
        // Invariant: quantity is between 1 and 20
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new DomainException("Quantity must be 1-" + MAX_QUANTITY + ", got " + quantity);
        }
    }

    public Money total() {
        return type.unitPrice().times(quantity);
    }

    public String description() {
        return quantity + " x " + type.description();
    }
}
