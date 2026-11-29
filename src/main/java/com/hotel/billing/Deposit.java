package com.hotel.billing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

/**
 * The deposit needed to confirm a booking: 30% of the booking total (rounded half up to the paisa).
 */
public record Deposit(Money amount) {

    public static final int PERCENT = 30;

    public Deposit {
        if (amount == null) {
            throw new DomainException("Deposit amount is required");
        }
    }

    public static Deposit requiredFor(Money bookingTotal) {
        return new Deposit(bookingTotal.percent(PERCENT));
    }

    /** True if the amount paid is at least the deposit. */
    public boolean isCoveredBy(Money paid) {
        return !paid.isLessThan(amount);
    }
}
