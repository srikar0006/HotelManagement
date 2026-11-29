package com.hotel.booking.cancellation;

import com.hotel.common.Percentage;

import java.time.Duration;

/**
 * More than 48h before check-in: 100% back. Between 24h and 48h: 50%. Less than 24h: nothing.
 */
public final class FlexiblePolicy implements CancellationPolicy {

    private static final Duration FULL_REFUND_BEFORE = Duration.ofHours(48);
    private static final Duration HALF_REFUND_BEFORE = Duration.ofHours(24);

    @Override
    public String name() {
        return "Flexible";
    }

    @Override
    public Percentage refundPercent(Duration timeBeforeCheckIn) {
        if (timeBeforeCheckIn.compareTo(FULL_REFUND_BEFORE) > 0) {
            return Percentage.of(100);
        }
        if (timeBeforeCheckIn.compareTo(HALF_REFUND_BEFORE) >= 0) {
            return Percentage.of(50);
        }
        return Percentage.ZERO;
    }
}
