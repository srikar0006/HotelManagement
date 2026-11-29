package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests WeekendSurcharge on a Thursday-to-Sunday stay (nights Thu, Fri, Sat). */
class WeekendSurchargeTest {

    private static final LocalDate THURSDAY = LocalDate.of(2027, 1, 14);
    private static final LocalDate SUNDAY = LocalDate.of(2027, 1, 17);

    private final BaseRatePricing base = BaseRatePricing.standard();
    private final PricingPolicy weekend = new WeekendSurcharge(base);

    @Test
    void fridayAndSaturdayCost20PercentMore() {
        assertEquals(Money.rupees(4_000), weekend.nightlyRate(RoomType.DOUBLE, THURSDAY));
        assertEquals(Money.rupees(4_800), weekend.nightlyRate(RoomType.DOUBLE, THURSDAY.plusDays(1)));
        assertEquals(Money.rupees(4_800), weekend.nightlyRate(RoomType.DOUBLE, THURSDAY.plusDays(2)));
    }

    @Test
    void thursdayToSundayStay() {
        StayPriceCalculator calculator = new StayPriceCalculator(base, weekend);
        List<NightPrice> nights = calculator.priceNights(RoomType.DOUBLE, 0, DateRange.of(THURSDAY, SUNDAY));

        assertEquals(3, nights.size(), "checkout day (Sunday) is not a night");
        assertEquals(Money.rupees(13_600), StayPriceCalculator.sum(nights));
        assertEquals(Money.rupees(800), nights.get(1).surcharges());
    }

    @Test
    void extraGuestFeeIsAddedPerNight() {
        StayPriceCalculator calculator = new StayPriceCalculator(base, base);
        List<NightPrice> nights = calculator.priceNights(RoomType.DOUBLE, 1, DateRange.of(THURSDAY, THURSDAY.plusDays(2)));
        assertEquals(Money.rupees(2 * (4_000 + 800)), StayPriceCalculator.sum(nights));
    }
}
