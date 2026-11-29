package com.hotel.infrastructure.payment;

import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentGateway;
import com.hotel.billing.PaymentMethod;
import com.hotel.billing.PaymentResult;
import com.hotel.common.Money;

import java.util.Objects;

/**
 * STUB of an Adapter to the real Razorpay API. It shows where the translation would happen:
 * our PaymentGateway calls -> Razorpay HTTP requests, and Razorpay responses -> PaymentResult.
 * Not connected to anything: every call is Declined so it can never pretend to take money.
 */
public final class RazorpayAdapter implements PaymentGateway {

    private final String keyId;

    public RazorpayAdapter(String keyId) {
        this.keyId = Objects.requireNonNull(keyId, "keyId");
    }

    @Override
    public PaymentResult charge(IdempotencyKey key, Money amount, PaymentMethod method) {
        // A real version would:
        //  1. POST /v1/orders with amount in paise (Razorpay also uses paise!) and the key as "receipt",
        //     sending the key in an "Idempotency-Key"-style header so retries are safe;
        //  2. map HTTP 200 + status "captured"  -> PaymentResult.Success(payment id, amount)
        //         HTTP 4xx / status "failed"   -> PaymentResult.Declined(error description)
        //         timeout / HTTP 5xx           -> PaymentResult.Unknown(...)
        return new PaymentResult.Declined("Razorpay adapter (key " + keyId + ") is a stub and not connected");
    }

    @Override
    public PaymentResult refund(IdempotencyKey key, String chargeTransactionId, Money amount) {
        // A real version would POST /v1/payments/{chargeTransactionId}/refund with the amount in paise.
        return new PaymentResult.Declined("Razorpay adapter is a stub and cannot refund");
    }
}
