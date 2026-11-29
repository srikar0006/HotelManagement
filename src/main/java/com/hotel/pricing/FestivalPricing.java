package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Decorator: festival nights (e.g. Diwali) add a fixed rupee premium to the wrapped policy's price.
 */
public final class FestivalPricing implements PricingPolicy {

    private final PricingPolicy inner;
    private final SeasonCalendar calendar;

    public FestivalPricing(PricingPolicy inner, SeasonCalendar calendar) {
        this.inner = Objects.requireNonNull(inner, "inner");
        this.calendar = Objects.requireNonNull(calendar, "calendar");
    }

    @Override
    public Money nightlyRate(RoomType type, LocalDate night) {
        return inner.nightlyRate(type, night).plus(calendar.festivalPremium(night));
    }
}
