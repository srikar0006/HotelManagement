package com.hotel.pricing.discount;

import com.hotel.common.Percentage;

/**
 * 10% off stays of 7 nights or more.
 */
public final class LongStayDiscount implements Discount {

    public static final int MIN_NIGHTS = 7;

    @Override
    public String name() {
        return "Long stay";
    }

    @Override
    public Percentage percentFor(DiscountContext context) {
        if (context.stay().numberOfNights() >= MIN_NIGHTS) {
            return Percentage.of(10);
        }
        return Percentage.ZERO;
    }
}
