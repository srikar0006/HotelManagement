package com.hotel.pricing.discount;

import com.hotel.common.Percentage;

/**
 * 10% off when booking at least 30 days before check-in.
 */
public final class EarlyBirdDiscount implements Discount {

    public static final int MIN_DAYS_AHEAD = 30;

    @Override
    public String name() {
        return "Early bird";
    }

    @Override
    public Percentage percentFor(DiscountContext context) {
        if (context.daysBeforeCheckIn() >= MIN_DAYS_AHEAD) {
            return Percentage.of(10);
        }
        return Percentage.ZERO;
    }
}
