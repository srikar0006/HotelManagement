package com.hotel.booking.cancellation;

import com.hotel.common.Percentage;

import java.time.Duration;

/**
 * A cheaper-in-spirit rate with no money back, whenever the guest cancels.
 */
public final class NonRefundablePolicy implements CancellationPolicy {

    @Override
    public String name() {
        return "Non-refundable";
    }

    @Override
    public Percentage refundPercent(Duration timeBeforeCheckIn) {
        return Percentage.ZERO;
    }
}
