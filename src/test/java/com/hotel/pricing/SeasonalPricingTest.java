package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests peak-season, festival and occupancy surcharges. */
class SeasonalPricingTest {

    // Peak season: nights of 20 Dec to 4 Jan (5 Jan is the checkout day, so not peak).
    private static final DateRange PEAK = DateRange.of(LocalDate.of(2027, 12, 20), LocalDate.of(2028, 1, 5));
    private static final LocalDate DIWALI = LocalDate.of(2027, 10, 29);

    private final SeasonCalendar calendar = new SeasonCalendar(List.of(PEAK), Map.of(DIWALI, Money.rupees(1_500)));
    private final BaseRatePricing base = BaseRatePricing.standard();

    @Test
    void peakNightsCost35PercentMore() {
        PricingPolicy seasonal = new SeasonalPricing(base, calendar);
        assertEquals(Money.rupees(5_400), seasonal.nightlyRate(RoomType.DOUBLE, LocalDate.of(2027, 12, 20)));
        assertEquals(Money.rupees(5_400), seasonal.nightlyRate(RoomType.DOUBLE, LocalDate.of(2028, 1, 4)));
    }

    @Test
    void nightsOutsideSeasonAreNormal() {
        PricingPolicy seasonal = new SeasonalPricing(base, calendar);
        assertEquals(Money.rupees(4_000), seasonal.nightlyRate(RoomType.DOUBLE, LocalDate.of(2027, 12, 19)));
        assertEquals(Money.rupees(4_000), seasonal.nightlyRate(RoomType.DOUBLE, LocalDate.of(2028, 1, 5)));
    }

    @Test
    void festivalAddsFixedPremium() {
        PricingPolicy festival = new FestivalPricing(base, calendar);
        assertEquals(Money.rupees(4_000 + 1_500), festival.nightlyRate(RoomType.DOUBLE, DIWALI));
        assertEquals(Money.rupees(4_000), festival.nightlyRate(RoomType.DOUBLE, DIWALI.plusDays(1)));
    }

    @Test
    void busyHotelAdds15PercentAbove80PercentOnly() {
        PricingPolicy at80 = new OccupancyPricing(base, night -> 80);
        PricingPolicy at81 = new OccupancyPricing(base, night -> 81);
        assertEquals(Money.rupees(9_000), at80.nightlyRate(RoomType.SUITE, DIWALI));
        assertEquals(Money.rupees(10_350), at81.nightlyRate(RoomType.SUITE, DIWALI));
    }

    @Test
    void overlappingSeasonsAreRejected() {
        DateRange overlapping = DateRange.of(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 1, 10));
        assertThrows(DomainException.class, () -> new SeasonCalendar(List.of(PEAK, overlapping), Map.of()));
    }

    @Test
    void missingBaseRateIsRejected() {
        assertThrows(DomainException.class, () -> new BaseRatePricing(Map.of(RoomType.SINGLE, Money.rupees(1))));
    }
}
