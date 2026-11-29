package com.hotel.billing;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.TestData;
import com.hotel.common.Money;
import com.hotel.guest.Guest;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 1,000 bookings against a payment provider where 30% of calls time out (sometimes AFTER the money
 * moved). Retries with the same idempotency key must mean: nobody is ever charged twice.
 */
class PaymentChaosTest {

    private static final int BOOKINGS = 1_000;

    @Test
    void thousandBookingsAtThirtyPercentFailureNeverDoubleCharge() {
        FakePaymentGateway chaotic = new FakePaymentGateway(30, new Random(42));
        CircuitBreaker breaker = new CircuitBreaker(1_000, Duration.ofSeconds(1), TestData.CLOCK);
        RetryingPaymentGateway gateway = new RetryingPaymentGateway(chaotic, breaker, duration -> { }, new Random(7));
        TestHotel hotel = new TestHotel(TestData.CLOCK, gateway);
        for (int number = 101; number <= 110; number++) {
            hotel.addRoom(number, RoomType.DOUBLE);
        }
        Guest guest = hotel.addGuest("G1");

        int confirmed = 0;
        int failed = 0;
        Money expectedDeposits = Money.ZERO;
        for (int i = 0; i < BOOKINGS; i++) {
            // 10 rooms x 100 different nights = 1,000 bookings that do not clash.
            BookingRequest request = BookingRequest.builder().guest(guest.id())
                    .stay(TestData.stay(1 + i / 10, 1)).roomType(RoomType.DOUBLE).build();
            IdempotencyKey key = IdempotencyKey.of("booking-" + i);
            try {
                Booking booking = hotel.bookingService.book(request, PaymentMethod.UPI, key);
                confirmed++;
                expectedDeposits = expectedDeposits.plus(Deposit.requiredFor(booking.total()).amount());
                // A nervous client presses "Book" again with the same key: same booking, no new charge.
                assertSame(booking, hotel.bookingService.book(request, PaymentMethod.UPI, key));
            } catch (PaymentFailedException e) {
                failed++;
            }
        }

        assertEquals(1, chaotic.maxChargesForAnyKey(), "zero double charges");
        assertEquals(BOOKINGS, confirmed + failed);
        assertTrue(chaotic.callCount() > BOOKINGS, "chaos really happened, so retries were needed");
        assertTrue(failed < 50, "with 3 retries almost every booking gets through, failed=" + failed);

        // Every confirmed booking paid exactly its deposit; failed ones are CANCELLED.
        long cancelled = hotel.bookings.findByStatus(BookingStatus.CANCELLED).size();
        assertEquals(failed, cancelled);
        Money paidOnFolios = hotel.bookings.findByStatus(BookingStatus.CONFIRMED).stream()
                .map(booking -> hotel.billing.amountPaid(booking.id()))
                .reduce(Money.ZERO, Money::plus);
        assertEquals(expectedDeposits, paidOnFolios);
    }
}
