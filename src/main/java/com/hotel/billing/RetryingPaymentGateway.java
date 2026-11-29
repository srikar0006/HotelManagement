package com.hotel.billing;

import com.hotel.common.Money;

import java.time.Duration;
import java.util.Objects;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Decorator around a real gateway: when the answer is Unknown it retries up to 3 more times with
 * the SAME idempotency key (so a retry can never charge twice), waiting longer each time
 * (exponential backoff: 100ms, 200ms, 400ms) plus a little random jitter so many clients
 * do not all retry at the same moment. A CircuitBreaker stops calls while the provider is down.
 */
public final class RetryingPaymentGateway implements PaymentGateway {

    public static final int MAX_RETRIES = 3;
    public static final Duration BASE_DELAY = Duration.ofMillis(100);

    /** How to wait between attempts. Tests pass a sleeper that does not really wait. */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration);

        /** A sleeper that really pauses the thread. */
        static Sleeper real() {
            return duration -> {
                try {
                    Thread.sleep(duration.toMillis());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            };
        }
    }

    private final PaymentGateway inner;
    private final CircuitBreaker breaker;
    private final Sleeper sleeper;
    private final Random random;

    public RetryingPaymentGateway(PaymentGateway inner, CircuitBreaker breaker, Sleeper sleeper, Random random) {
        this.inner = Objects.requireNonNull(inner);
        this.breaker = Objects.requireNonNull(breaker);
        this.sleeper = Objects.requireNonNull(sleeper);
        this.random = Objects.requireNonNull(random);
    }

    @Override
    public PaymentResult charge(IdempotencyKey key, Money amount, PaymentMethod method) {
        return withRetries(() -> inner.charge(key, amount, method));
    }

    @Override
    public PaymentResult refund(IdempotencyKey key, String chargeTransactionId, Money amount) {
        return withRetries(() -> inner.refund(key, chargeTransactionId, amount));
    }

    /** Wait time before retry number (attempt + 1): 100ms x 2^attempt + jitter of up to 100ms. */
    public Duration backoff(int attempt) {
        long exponential = BASE_DELAY.toMillis() * (1L << attempt);
        long jitter = random.nextInt((int) BASE_DELAY.toMillis());
        return Duration.ofMillis(exponential + jitter);
    }

    private PaymentResult withRetries(Supplier<PaymentResult> call) {
        PaymentResult result = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            if (!breaker.allowRequest()) {
                return new PaymentResult.Declined("Payment service is temporarily unavailable, please try later");
            }
            result = call.get();
            if (!(result instanceof PaymentResult.Unknown)) {
                // Success or Declined are both real answers: the provider is working.
                breaker.recordSuccess();
                return result;
            }
            breaker.recordFailure();
            if (attempt < MAX_RETRIES) {
                sleeper.sleep(backoff(attempt));
            }
        }
        return result;
    }
}
