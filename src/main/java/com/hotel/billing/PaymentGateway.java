package com.hotel.billing;

import com.hotel.common.Money;

/**
 * Port to an external payment provider (Razorpay, a fake for tests, ...).
 * Contract: calling twice with the same IdempotencyKey moves money at most once and returns
 * the same final result.
 */
public interface PaymentGateway {

    PaymentResult charge(IdempotencyKey key, Money amount, PaymentMethod method);

    /** Gives back (part of) an earlier successful charge. */
    PaymentResult refund(IdempotencyKey key, String chargeTransactionId, Money amount);
}
