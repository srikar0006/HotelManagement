package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Shows that the ORDER in which decorators wrap each other changes the price.
 * That is why HotelApp builds the chain in one documented place.
 */
class DecoratorOrderTest {

    /** A Friday that is also a festival with a ₹1,000 premium. */
    private static final LocalDate FESTIVAL_FRIDAY = LocalDate.of(2027, 1, 15);

    private final BaseRatePricing base = BaseRatePricing.standard();
    private final SeasonCalendar calendar = new SeasonCalendar(List.of(), Map.of(FESTIVAL_FRIDAY, Money.rupees(1_000)));

    @Test
    void weekendOutsideFestivalInside() {
        // Weekend +20% is applied to (base + festival premium): (4,000 + 1,000) x 1.2 = 6,000
        PricingPolicy policy = new WeekendSurcharge(new FestivalPricing(base, calendar));
        assertEquals(Money.rupees(6_000), policy.nightlyRate(RoomType.DOUBLE, FESTIVAL_FRIDAY));
    }

    @Test
    void festivalOutsideWeekendInside() {
        // Festival premium is added after the weekend %: 4,000 x 1.2 + 1,000 = 5,800
        PricingPolicy policy = new FestivalPricing(new WeekendSurcharge(base), calendar);
        assertEquals(Money.rupees(5_800), policy.nightlyRate(RoomType.DOUBLE, FESTIVAL_FRIDAY));
    }

    @Test
    void theTwoOrdersReallyDiffer() {
        PricingPolicy a = new WeekendSurcharge(new FestivalPricing(base, calendar));
        PricingPolicy b = new FestivalPricing(new WeekendSurcharge(base), calendar);
        assertNotEquals(a.nightlyRate(RoomType.DOUBLE, FESTIVAL_FRIDAY), b.nightlyRate(RoomType.DOUBLE, FESTIVAL_FRIDAY));
    }

    @Test
    void percentageDecoratorsCompound() {
        // Seasonal 35% on top of weekend 20%: 4,000 x 1.2 x 1.35 = 6,480 (not 4,000 x 1.55 = 6,200).
        SeasonCalendar peak = new SeasonCalendar(
                List.of(com.hotel.common.DateRange.of(FESTIVAL_FRIDAY, FESTIVAL_FRIDAY.plusDays(1))), Map.of());
        PricingPolicy policy = new SeasonalPricing(new WeekendSurcharge(base), peak);
        assertEquals(Money.rupees(6_480), policy.nightlyRate(RoomType.DOUBLE, FESTIVAL_FRIDAY));
    }
}
