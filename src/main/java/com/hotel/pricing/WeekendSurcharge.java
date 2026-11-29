package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Decorator: Friday and Saturday nights cost 20% more than whatever the wrapped policy says.
 */
public final class WeekendSurcharge implements PricingPolicy {

    public static final int PERCENT = 20;

    private final PricingPolicy inner;

    public WeekendSurcharge(PricingPolicy inner) {
        this.inner = Objects.requireNonNull(inner, "inner");
    }

    @Override
    public Money nightlyRate(RoomType type, LocalDate night) {
        Money price = inner.nightlyRate(type, night);
        if (isWeekendNight(night)) {
            return price.plusPercent(PERCENT);
        }
        return price;
    }

    static boolean isWeekendNight(LocalDate night) {
        DayOfWeek day = night.getDayOfWeek();
        return day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY;
    }
}
