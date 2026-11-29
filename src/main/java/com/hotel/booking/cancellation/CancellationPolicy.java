package com.hotel.booking.cancellation;

import com.hotel.booking.RatePlan;
import com.hotel.common.Money;
import com.hotel.common.Percentage;

import java.time.Duration;

/**
 * Strategy deciding how much money a guest gets back when cancelling.
 */
public interface CancellationPolicy {

    String name();

    /** Percentage of the amount paid that is refunded, given how long before check-in they cancel. */
    Percentage refundPercent(Duration timeBeforeCheckIn);

    /** The refund in rupees. Invariant: never more than what was paid. */
    default Money refundFor(Money amountPaid, Duration timeBeforeCheckIn) {
        Money refund = refundPercent(timeBeforeCheckIn).of(amountPaid);
        return Money.min(refund, amountPaid);
    }

    /** The policy that belongs to a rate plan. */
    static CancellationPolicy forPlan(RatePlan plan) {
        return switch (plan) {
            case FLEXIBLE -> new FlexiblePolicy();
            case NON_REFUNDABLE -> new NonRefundablePolicy();
        };
    }
}
