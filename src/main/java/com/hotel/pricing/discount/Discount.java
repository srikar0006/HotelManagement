package com.hotel.pricing.discount;

import com.hotel.common.Percentage;

/**
 * A percentage discount rule (Strategy). Returns Percentage.ZERO when it does not apply.
 * Only the single best one is used - see DiscountStackingRule.
 */
public interface Discount {

    /** Short name shown on the price breakdown, e.g. "Early bird". */
    String name();

    Percentage percentFor(DiscountContext context);
}
