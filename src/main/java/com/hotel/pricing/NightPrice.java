package com.hotel.pricing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.LocalDate;

/**
 * The price of one night, split into base rate, surcharges and extra-guest fees.
 */
public record NightPrice(LocalDate night, Money baseRate, Money surcharges, Money extraGuestFee) {

    public NightPrice {
        // Invariant: every part of a night's price is present (Money itself is never negative)
        if (night == null || baseRate == null || surcharges == null || extraGuestFee == null) {
            throw new DomainException("A night price needs a date and all its parts");
        }
    }

    public Money total() {
        return baseRate.plus(surcharges).plus(extraGuestFee);
    }
}
