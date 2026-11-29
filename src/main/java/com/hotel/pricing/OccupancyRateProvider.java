package com.hotel.pricing;

import java.time.LocalDate;

/**
 * Port: tells pricing how full the hotel is on a night (0-100%).
 * Implemented in the booking package, so pricing never depends on bookings directly.
 */
@FunctionalInterface
public interface OccupancyRateProvider {

    int occupancyPercent(LocalDate night);
}
