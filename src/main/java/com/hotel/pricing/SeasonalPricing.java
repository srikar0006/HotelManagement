package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Decorator: nights in a peak season cost 35% more than whatever the wrapped policy says.
 */
public final class SeasonalPricing implements PricingPolicy {

    public static final int PEAK_PERCENT = 35;

    private final PricingPolicy inner;
    private final SeasonCalendar calendar;

    public SeasonalPricing(PricingPolicy inner, SeasonCalendar calendar) {
        this.inner = Objects.requireNonNull(inner, "inner");
        this.calendar = Objects.requireNonNull(calendar, "calendar");
    }

    @Override
    public Money nightlyRate(RoomType type, LocalDate night) {
        Money price = inner.nightlyRate(type, night);
        if (calendar.isPeak(night)) {
            return price.plusPercent(PEAK_PERCENT);
        }
        return price;
    }
}
