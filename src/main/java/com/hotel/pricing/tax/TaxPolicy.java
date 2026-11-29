package com.hotel.pricing.tax;

import com.hotel.common.Money;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out tax. Tax is decided PER NIGHT, on that night's price after discount.
 */
public interface TaxPolicy {

    /** Tax on one night whose (discounted) price is the given amount. */
    Money taxForNight(Money nightlyAmount);

    /**
     * Tax for a whole stay. The total discount is shared between nights in proportion to each
     * night's price (so a ₹100 discount on nights of ₹3,000 and ₹1,000 takes ₹75 and ₹25).
     */
    default Money taxForStay(List<Money> nightlyAmounts, Money totalDiscount) {
        Money tax = Money.ZERO;
        for (Money taxable : discountedNights(nightlyAmounts, totalDiscount)) {
            tax = tax.plus(taxForNight(taxable));
        }
        return tax;
    }

    /** Each night's price minus its share of the discount. The shares add up exactly to the discount. */
    static List<Money> discountedNights(List<Money> nightlyAmounts, Money totalDiscount) {
        long subtotal = nightlyAmounts.stream().mapToLong(Money::paise).sum();
        List<Money> result = new ArrayList<>();
        long discountLeft = totalDiscount.paise();
        for (int i = 0; i < nightlyAmounts.size(); i++) {
            Money night = nightlyAmounts.get(i);
            boolean lastNight = i == nightlyAmounts.size() - 1;
            // The last night takes whatever is left, so rounding never loses or invents a paisa.
            long share = lastNight ? discountLeft : proportionalShare(totalDiscount.paise(), night.paise(), subtotal);
            share = Math.min(share, Math.min(discountLeft, night.paise()));
            discountLeft -= share;
            result.add(night.minus(Money.ofPaise(share)));
        }
        return List.copyOf(result);
    }

    /** discount * part / whole, in whole paise, rounded half up (integers only, never double). */
    private static long proportionalShare(long discount, long part, long whole) {
        if (whole == 0) {
            return 0;
        }
        return (Math.multiplyExact(discount, part) + whole / 2) / whole;
    }
}
