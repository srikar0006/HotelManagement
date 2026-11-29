package com.hotel.pricing.discount;

import com.hotel.common.Percentage;

import java.time.Duration;

/**
 * 15% off when booking less than 24 hours before check-in AND the hotel is less than 50% full.
 */
public final class LastMinuteDiscount implements Discount {

    public static final Duration WINDOW = Duration.ofHours(24);
    public static final int MAX_OCCUPANCY_PERCENT = 50;

    @Override
    public String name() {
        return "Last minute";
    }

    @Override
    public Percentage percentFor(DiscountContext context) {
        boolean soon = context.timeUntilCheckIn().compareTo(WINDOW) < 0;
        boolean quiet = context.hotelOccupancyPercent() < MAX_OCCUPANCY_PERCENT;
        if (soon && quiet) {
            return Percentage.of(15);
        }
        return Percentage.ZERO;
    }
}
