package com.hotel.booking;

/**
 * The kind of rate a guest books, which decides what happens if they cancel.
 * The matching CancellationPolicy is chosen in BookingService.
 */
public enum RatePlan {
    FLEXIBLE,
    NON_REFUNDABLE
}
