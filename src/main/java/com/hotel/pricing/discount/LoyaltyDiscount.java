package com.hotel.pricing.discount;

import com.hotel.common.Percentage;

/**
 * Loyalty members save: SILVER 5%, GOLD 10%, PLATINUM 15%.
 */
public final class LoyaltyDiscount implements Discount {

    @Override
    public String name() {
        return "Loyalty";
    }

    @Override
    public Percentage percentFor(DiscountContext context) {
        return switch (context.tier()) {
            case NONE -> Percentage.ZERO;
            case SILVER -> Percentage.of(5);
            case GOLD -> Percentage.of(10);
            case PLATINUM -> Percentage.of(15);
        };
    }
}
