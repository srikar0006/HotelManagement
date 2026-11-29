package com.hotel.pricing.tax;

import com.hotel.common.Money;
import com.hotel.common.Percentage;

/**
 * Indian GST on hotel rooms: 12% if the night costs up to ₹7,500, otherwise 18%.
 */
public final class GstSlabPolicy implements TaxPolicy {

    public static final Money SLAB_LIMIT = Money.rupees(7_500);
    public static final Percentage LOWER_RATE = Percentage.of(12);
    public static final Percentage HIGHER_RATE = Percentage.of(18);

    /** The GST rate for a night at this price. */
    public Percentage rateFor(Money nightlyAmount) {
        return nightlyAmount.isGreaterThan(SLAB_LIMIT) ? HIGHER_RATE : LOWER_RATE;
    }

    @Override
    public Money taxForNight(Money nightlyAmount) {
        return rateFor(nightlyAmount).of(nightlyAmount);
    }
}
