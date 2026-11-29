package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Decorator: when the hotel is more than 80% full on a night, that night costs 15% more.
 */
public final class OccupancyPricing implements PricingPolicy {

    public static final int THRESHOLD_PERCENT = 80;
    public static final int SURCHARGE_PERCENT = 15;

    private final PricingPolicy inner;
    private final OccupancyRateProvider occupancy;

    public OccupancyPricing(PricingPolicy inner, OccupancyRateProvider occupancy) {
        this.inner = Objects.requireNonNull(inner, "inner");
        this.occupancy = Objects.requireNonNull(occupancy, "occupancy");
    }

    @Override
    public Money nightlyRate(RoomType type, LocalDate night) {
        Money price = inner.nightlyRate(type, night);
        if (occupancy.occupancyPercent(night) > THRESHOLD_PERCENT) {
            return price.plusPercent(SURCHARGE_PERCENT);
        }
        return price;
    }
}
