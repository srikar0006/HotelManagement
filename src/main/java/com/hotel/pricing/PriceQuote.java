package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.pricing.discount.DiscountStackingRule;
import com.hotel.room.RoomType;

import java.util.List;

/**
 * An immutable price breakdown for a stay: base, surcharges, extra guests, discount, tax, total.
 * Every total is calculated from the parts, so the numbers always add up.
 */
public record PriceQuote(RoomType roomType, DateRange stay, List<NightPrice> nights,
                         DiscountStackingRule.Outcome discount, Money tax) {

    public PriceQuote {
        if (roomType == null || stay == null || nights == null || discount == null || tax == null) {
            throw new DomainException("A price quote needs all its parts");
        }
        nights = List.copyOf(nights);
        // Invariant: there is exactly one price per night of the stay
        if (nights.size() != stay.numberOfNights()) {
            throw new DomainException("Quote has " + nights.size() + " night prices for a "
                    + stay.numberOfNights() + "-night stay");
        }
        // Invariant: the discount never exceeds the subtotal
        Money subtotal = StayPriceCalculator.sum(nights);
        if (discount.total().isGreaterThan(subtotal)) {
            throw new DomainException("Discount " + discount.total() + " exceeds subtotal " + subtotal);
        }
    }

    public Money baseTotal() {
        return nights.stream().map(NightPrice::baseRate).reduce(Money.ZERO, Money::plus);
    }

    public Money surchargeTotal() {
        return nights.stream().map(NightPrice::surcharges).reduce(Money.ZERO, Money::plus);
    }

    public Money extraGuestTotal() {
        return nights.stream().map(NightPrice::extraGuestFee).reduce(Money.ZERO, Money::plus);
    }

    /** Base + surcharges + extra guests, before discount. */
    public Money subtotal() {
        return StayPriceCalculator.sum(nights);
    }

    public Money discountTotal() {
        return discount.total();
    }

    /** What the guest pays for the room, before tax. */
    public Money preTaxTotal() {
        return subtotal().minus(discountTotal());
    }

    public Money total() {
        return preTaxTotal().plus(tax);
    }

    @Override
    public String toString() {
        return String.join(System.lineSeparator(),
                "Price for " + roomType + ", " + stay,
                "  Base rate        " + baseTotal(),
                "  Surcharges       " + surchargeTotal(),
                "  Extra guests     " + extraGuestTotal(),
                "  Subtotal         " + subtotal(),
                "  Discount        -" + discountTotal() + "  (" + discount.description() + ")",
                "  Before tax       " + preTaxTotal(),
                "  GST              " + tax,
                "  TOTAL            " + total());
    }
}
