package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Prices a whole stay night by night. It uses two policies: the plain base rate (to show the
 * base price and enforce the 50% floor) and the full decorated policy (base + all surcharges).
 */
public final class StayPriceCalculator {

    public static final Money EXTRA_GUEST_FEE = Money.rupees(800);

    private final PricingPolicy basePolicy;
    private final PricingPolicy fullPolicy;

    public StayPriceCalculator(PricingPolicy basePolicy, PricingPolicy fullPolicy) {
        this.basePolicy = Objects.requireNonNull(basePolicy, "basePolicy");
        this.fullPolicy = Objects.requireNonNull(fullPolicy, "fullPolicy");
    }

    /** One NightPrice for every night of the stay. extraGuests = paying guests above base occupancy. */
    public List<NightPrice> priceNights(RoomType type, int extraGuests, DateRange stay) {
        if (extraGuests < 0) {
            throw new DomainException("Extra guests cannot be negative: " + extraGuests);
        }
        return stay.nights().stream()
                .map(night -> priceOneNight(type, extraGuests, night))
                .toList();
    }

    /** Adds up all nights' totals. */
    public static Money sum(List<NightPrice> nights) {
        return nights.stream().map(NightPrice::total).reduce(Money.ZERO, Money::plus);
    }

    private NightPrice priceOneNight(RoomType type, int extraGuests, LocalDate night) {
        Money base = basePolicy.nightlyRate(type, night);
        Money full = fullPolicy.nightlyRate(type, night);
        // Decorators only ever add, so full >= base and the difference is the surcharge.
        Money surcharges = full.minus(base);
        Money extras = EXTRA_GUEST_FEE.times(extraGuests);
        return new NightPrice(night, base, surcharges, extras);
    }
}
