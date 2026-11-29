package com.hotel.infrastructure.payment;

import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentGateway;
import com.hotel.billing.PaymentMethod;
import com.hotel.billing.PaymentResult;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * A pretend payment provider for tests and demos. It remembers every idempotency key, so the same
 * key always gets the same result and money moves at most once. In chaos mode a percentage of
 * calls answer Unknown - sometimes BEFORE the money moved, sometimes AFTER (the nasty case).
 */
public final class FakePaymentGateway implements PaymentGateway {

    private final int chaosPercent;
    private final Random random;
    private final Set<PaymentMethod> decliningMethods = EnumSet.noneOf(PaymentMethod.class);
    private final Map<IdempotencyKey, PaymentResult> processed = new HashMap<>();
    private final Map<IdempotencyKey, Integer> timesMoneyMoved = new HashMap<>();
    private long capturedPaise;
    private int callCount;
    private long nextTransaction = 1;

    public FakePaymentGateway(int chaosPercent, Random random) {
        if (chaosPercent < 0 || chaosPercent > 100) {
            throw new DomainException("Chaos percent must be 0-100, got " + chaosPercent);
        }
        this.chaosPercent = chaosPercent;
        this.random = random;
    }

    /** A gateway that always works. */
    public static FakePaymentGateway reliable() {
        return new FakePaymentGateway(0, new Random(0));
    }

    /** From now on, every charge with this method is declined (e.g. to simulate a blocked card). */
    public synchronized void declineMethod(PaymentMethod method) {
        decliningMethods.add(method);
    }

    @Override
    public synchronized PaymentResult charge(IdempotencyKey key, Money amount, PaymentMethod method) {
        callCount++;
        if (chaosStrikes()) {
            if (random.nextBoolean()) {
                return new PaymentResult.Unknown("Timeout before the request reached the bank");
            }
            processCharge(key, amount, method);
            return new PaymentResult.Unknown("Timeout after the bank processed the payment");
        }
        return processCharge(key, amount, method);
    }

    @Override
    public synchronized PaymentResult refund(IdempotencyKey key, String chargeTransactionId, Money amount) {
        callCount++;
        if (chaosStrikes()) {
            return new PaymentResult.Unknown("Timeout during refund");
        }
        PaymentResult earlier = processed.get(key);
        if (earlier != null) {
            return earlier;
        }
        PaymentResult result = new PaymentResult.Success("RFD-" + nextTransaction++, amount);
        capturedPaise -= amount.paise();
        processed.put(key, result);
        return result;
    }

    private PaymentResult processCharge(IdempotencyKey key, Money amount, PaymentMethod method) {
        PaymentResult earlier = processed.get(key);
        if (earlier != null) {
            return earlier; // same key: same answer, no new charge
        }
        PaymentResult result;
        if (decliningMethods.contains(method)) {
            result = new PaymentResult.Declined(method + " payments are being declined by the bank");
        } else {
            result = new PaymentResult.Success("TXN-" + nextTransaction++, amount);
            capturedPaise += amount.paise();
            timesMoneyMoved.merge(key, 1, Integer::sum);
        }
        processed.put(key, result);
        return result;
    }

    private boolean chaosStrikes() {
        return random.nextInt(100) < chaosPercent;
    }

    // ---- for tests ------------------------------------------------------------------------

    /** The highest number of times money moved for any single key. Must never exceed 1. */
    public synchronized int maxChargesForAnyKey() {
        return timesMoneyMoved.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /** Money charged minus money refunded. */
    public synchronized Money capturedTotal() {
        return Money.ofPaise(capturedPaise);
    }

    public synchronized int callCount() {
        return callCount;
    }
}
