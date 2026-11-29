package com.hotel.pricing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * The innermost pricing policy: a fixed rate per room type, the same every night.
 * Default rates: SINGLE ₹2,500, DOUBLE ₹4,000, SUITE ₹9,000.
 */
public final class BaseRatePricing implements PricingPolicy {

    private final Map<RoomType, Money> rates;

    public BaseRatePricing(Map<RoomType, Money> rates) {
        // Invariant: every room type has a base rate
        for (RoomType type : RoomType.values()) {
            if (!rates.containsKey(type)) {
                throw new DomainException("Missing base rate for " + type);
            }
        }
        this.rates = new EnumMap<>(rates);
    }

    /** The hotel's standard rates. */
    public static BaseRatePricing standard() {
        return new BaseRatePricing(Map.of(
                RoomType.SINGLE, Money.rupees(2_500),
                RoomType.DOUBLE, Money.rupees(4_000),
                RoomType.SUITE, Money.rupees(9_000)));
    }

    @Override
    public Money nightlyRate(RoomType type, LocalDate night) {
        return rates.get(type);
    }

    /** A copy of all rates, e.g. for the CheapestRoomAllocator. */
    public Map<RoomType, Money> rates() {
        return Map.copyOf(rates);
    }
}
