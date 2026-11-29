package com.hotel.billing;

import com.hotel.MutableClock;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests CircuitBreaker states and RetryingPaymentGateway's retries, backoff and fail-fast. */
class CircuitBreakerTest {

    private final MutableClock clock = new MutableClock(TestData.NOW, TestData.HOTEL_ZONE);
    private final CircuitBreaker breaker = new CircuitBreaker(3, Duration.ofSeconds(30), clock);

    @Test
    void invalidSettingsAreRejected() {
        assertThrows(DomainException.class, () -> new CircuitBreaker(0, Duration.ofSeconds(1), clock));
        assertThrows(DomainException.class, () -> new CircuitBreaker(1, Duration.ZERO, clock));
    }

    @Test
    void opensAfterThresholdFailuresInARow() {
        breaker.recordFailure();
        breaker.recordFailure();
        assertEquals(CircuitBreaker.State.CLOSED, breaker.state());
        breaker.recordFailure();
        assertEquals(CircuitBreaker.State.OPEN, breaker.state());
        assertFalse(breaker.allowRequest());
    }

    @Test
    void successResetsTheCount() {
        breaker.recordFailure();
        breaker.recordFailure();
        breaker.recordSuccess();
        breaker.recordFailure();
        assertEquals(CircuitBreaker.State.CLOSED, breaker.state());
    }

    @Test
    void halfOpenAfterCoolDownThenClosesOnSuccess() {
        openTheBreaker();
        clock.advance(Duration.ofSeconds(29));
        assertEquals(CircuitBreaker.State.OPEN, breaker.state());
        clock.advance(Duration.ofSeconds(1));
        assertEquals(CircuitBreaker.State.HALF_OPEN, breaker.state());
        assertTrue(breaker.allowRequest());

        breaker.recordSuccess();
        assertEquals(CircuitBreaker.State.CLOSED, breaker.state());
    }

    @Test
    void failedTrialCallReopensImmediately() {
        openTheBreaker();
        clock.advance(Duration.ofSeconds(30));
        assertEquals(CircuitBreaker.State.HALF_OPEN, breaker.state());
        breaker.recordFailure();
        assertEquals(CircuitBreaker.State.OPEN, breaker.state());
    }

    // ---- RetryingPaymentGateway ----------------------------------------------------------

    /** A gateway that always times out and remembers which keys it was called with. */
    private static final class AlwaysUnknown implements PaymentGateway {
        final List<IdempotencyKey> keysSeen = new ArrayList<>();

        @Override
        public PaymentResult charge(IdempotencyKey key, Money amount, PaymentMethod method) {
            keysSeen.add(key);
            return new PaymentResult.Unknown("timeout");
        }

        @Override
        public PaymentResult refund(IdempotencyKey key, String id, Money amount) {
            return new PaymentResult.Unknown("timeout");
        }
    }

    @Test
    void retriesThreeTimesWithTheSameKeyAndGrowingWaits() {
        AlwaysUnknown flaky = new AlwaysUnknown();
        List<Duration> waits = new ArrayList<>();
        CircuitBreaker relaxed = new CircuitBreaker(100, Duration.ofSeconds(30), clock);
        RetryingPaymentGateway retrying = new RetryingPaymentGateway(flaky, relaxed, waits::add, new Random(1));

        PaymentResult result = retrying.charge(IdempotencyKey.of("K1"), Money.rupees(100), PaymentMethod.CARD);

        assertInstanceOf(PaymentResult.Unknown.class, result);
        assertEquals(4, flaky.keysSeen.size(), "1 try + 3 retries");
        assertTrue(flaky.keysSeen.stream().allMatch(key -> key.equals(IdempotencyKey.of("K1"))), "same key every time");
        assertEquals(3, waits.size());
        // Exponential: 100-199ms, 200-299ms, 400-499ms (base x 2^n plus up to 100ms jitter).
        assertTrue(waits.get(0).toMillis() >= 100 && waits.get(0).toMillis() < 200);
        assertTrue(waits.get(1).toMillis() >= 200 && waits.get(1).toMillis() < 300);
        assertTrue(waits.get(2).toMillis() >= 400 && waits.get(2).toMillis() < 500);
    }

    @Test
    void openBreakerFailsFastWithoutCallingTheProvider() {
        AlwaysUnknown flaky = new AlwaysUnknown();
        RetryingPaymentGateway retrying = new RetryingPaymentGateway(flaky, breaker, duration -> { }, new Random(1));

        retrying.charge(IdempotencyKey.of("K1"), Money.rupees(100), PaymentMethod.CARD); // 3 failures -> OPEN
        int callsSoFar = flaky.keysSeen.size();
        PaymentResult second = retrying.charge(IdempotencyKey.of("K2"), Money.rupees(100), PaymentMethod.CARD);

        assertInstanceOf(PaymentResult.Declined.class, second);
        assertEquals(callsSoFar, flaky.keysSeen.size(), "provider was not called while OPEN");
    }

    private void openTheBreaker() {
        breaker.recordFailure();
        breaker.recordFailure();
        breaker.recordFailure();
    }
}
